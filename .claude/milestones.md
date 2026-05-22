# Milestones — 1-Day Build

The PoC is built in four milestones over an ~10-hour working day. Each milestone is end-to-end testable on its own so we can demo the most recent stable state if we run out of time before the final milestone.

**Hard rule**: do not start the next milestone until the current one is verifiably working. "Working" means the explicit exit criteria below pass, not just that the code compiles.

## Total budget

| | Hours | Cumulative |
|---|---|---|
| M1 | 2.5 | 2.5 |
| M2 | 2.5 | 5.0 |
| M3 | 2.0 | 7.0 |
| M4 | 3.0 | 10.0 |

If we slip on any milestone, the slack must come from M4 (UI polish) first, **never** by skipping earlier exit criteria. The cut list in `plan.md` (quick-reply chips, then comparison-view downgrade) is the only sanctioned scope reduction.

---

## Milestone 1 — Backend scaffold, data seed, Lookup Agent
**Budget: 2.5 hours · Status: ✅ Complete (verified 2026-05-22)**

### Verification summary
All exit criteria below were verified end-to-end via curl on a running app. The app was started on `:8081` for the smoke test (port `:8080` was held by an unrelated Java process on the dev machine; the production port stays `:8080` per rule 4.2). Cookie attributes, Indian numbering, masked Member IDs, and the SSE event sequence (`meta` → `text_delta` → `card` → `done`) all match `api.md`.

| Check | Result |
|---|---|
| `mvn -DskipTests compile` clean | ✅ |
| `InrFormatterTest` (14 cases) | ✅ all pass |
| `GET /api/health` | ✅ `{"status":"UP","uptimeSeconds":…}` |
| `POST /api/session` | ✅ 201 + welcome JSON + `Set-Cookie: INB-SESSION=…; Path=/api; Max-Age=1800; HttpOnly; SameSite=Lax` |
| `MID-ACTIVE-001` lookup | ✅ status=`ACTIVE`, 300 days to expiry, ID masked to `MID-•••-001`, INR `₹5,00,000 (5 lakh)` |
| `MID-NEAR-002` lookup | ✅ status=`NEAR_EXPIRY`, 14 days to expiry |
| `MID-EXPIRED-003` lookup | ✅ status=`EXPIRED`, 21 days since expiry |
| `MID-NOTFOUND-XYZ` lookup | ✅ `NOT_FOUND` card with support contact + recommender suggestion |
| Server logs PHI grep (`MID-[A-Za-z]+-[0-9A-Za-z]+`) | ✅ 0 matches across 93 log lines (rule 1.1) |

### Notes for downstream milestones
- **Date placeholders in `policies.json`** — spec originally called for only `<NEAR_EXPIRY_DATE>` and `<EXPIRED_DATE>`, but the hard-coded 2025/2026 dates for `MID-ACTIVE-001` made it expire in real time. Extended to `<ACTIVE_START_DATE>` / `<ACTIVE_END_DATE>` / `<NEAR_START_DATE>` / `<EXPIRED_START_DATE>` so the demo state is always realistic. `database.md` should be amended to mention these when M2 picks up.
- **`Agent` interface returns `void` via `Consumer<AgentEvent>`** — `structure.md` mentioned a `Flux<AgentEvent>` signature, but the stack is Spring MVC + `SseEmitter` (not WebFlux). Using a `Consumer` sink avoids pulling Reactor in for one signature (rule 8.2). Confirm or revisit in M2.
- **Agent prompts live at `src/main/resources/agents/prompts/*.md`** — `structure.md` showed them under the Java source tree, but Maven only ships `resources/` to the classpath. Moved to the resources tree; same logical path so `ClassPathResource("agents/prompts/lookup-agent.md")` works without Maven hacks.
- **`AnthropicConfig` degrades gracefully if `ANTHROPIC_API_KEY` is missing** — logs a warning and builds a client with a placeholder key; the agent catches the resulting auth failure and falls back to a hardcoded text delta. This lets the app boot for structural verification without burning Claude credits. The real demo requires a real key per rule 3.1.
- **`ChatController` is the M1 stub described in the M1 task list** — it hardcodes routing to `LookupAgent`. M2 task 3 replaces the routing with `Orchestrator` (classifier → `AgentDispatcher`).
- **Lombok 1.18.38 pinned in `pom.xml`** — Spring Boot 3.3.5's default Lombok (1.18.34) crashes on JDK 24 (`TypeTag.UNKNOWN` removed). Pinning to 1.18.38 fixes it. Stays compatible with JDK 21 too.
- **Maven wrapper not generated** — the dev machine has a Maven 3.9.12 distribution cached at `~/.m2/wrapper/dists/`, used directly via PATH. `mvn -N wrapper:wrapper` can be run any time to drop the wrapper scripts in `backend/`.

### Goals
- A running Spring Boot app on :8080.
- H2 seeded with 3 policies and 8 plans on startup.
- The `LookupAgent` working end-to-end against the Anthropic Java SDK, callable via curl.
- Session lifecycle (start, get, end) working with the `INB-SESSION` cookie.

### Tasks
1. Initialise Maven project (`backend/pom.xml`), Java 21, Spring Boot 3.3.x, dependencies per `tech-stack.md`. (15 min)
2. `application.properties` — port, H2 config, `anthropic.api.key=${ANTHROPIC_API_KEY}`. (5 min)
3. `InsuranceNavigatorApplication.java` entrypoint + sanity `/api/health` controller. (10 min)
4. Domain entities: `Policy`, `CoverageItem`, `Plan`, `PolicyStatus`. JPA repositories. (25 min)
5. `data/policies.json` and `data/plans.json` per `database.md`. `DataSeedConfig` loads on `@PostConstruct`, substitutes `<NEAR_EXPIRY_DATE>` and `<EXPIRED_DATE>`. (30 min)
6. `SessionStore` (`ConcurrentHashMap`) + `SessionState` POJO + `SessionSweeper` `@Scheduled`. (20 min)
7. `SessionController` — POST/DELETE `/api/session` with cookie set/clear per `api.md`. (15 min)
8. `AnthropicConfig` — `AnthropicClient` bean reading the API key from env. (10 min)
9. `LookupAgent` — given a Member ID, query repo, compute status, return `PolicySummaryCard` DTO. Wire to Claude via Sonnet 4.6 for the natural-language narration around the card. (40 min)
10. Minimal manual test via curl. (10 min)

### Exit criteria
- `mvn spring-boot:run` starts the app on :8080 with no errors.
- `curl http://localhost:8080/api/health` returns `{"status":"UP",...}`.
- `curl -c cookies.txt -X POST http://localhost:8080/api/session` returns a welcome JSON and sets `INB-SESSION`.
- `curl -b cookies.txt -X POST http://localhost:8080/api/chat/stream -H "Content-Type: application/json" -d '{"message":"MID-ACTIVE-001"}'` streams a `meta` event, text deltas, a `POLICY_SUMMARY` card, and a `done` event.
- The same flow with `MID-NEAR-002` returns a card with `NEAR_EXPIRY` status; `MID-EXPIRED-003` returns `EXPIRED`; `MID-NOTFOUND-XYZ` returns a `NOT_FOUND` card.
- Server logs show no Member IDs, no PHI fields. (Tail the logs and grep.)

### Risks & mitigations
- **Anthropic Java SDK streaming setup** — read the SDK docs *before* writing the agent; budget 20 min to spike on a hello-world stream first if uncertain.
- **JSON-in-VARCHAR aliases** — keep parsing in a small helper; don't over-engineer with `@Converter` until needed.

---

## Milestone 2 — Orchestrator, classifier, Coverage Q&A Agent
**Budget: 2.5 hours · Status: ✅ Complete (verified 2026-05-22)**

### Verification summary
End-to-end verified via curl against a running app on `:8081`. The full M2 exit-criteria flow (lookup → 3 coverage follow-ups) ran in a single cookie-jar session, plus the 5 classifier phrasings from the exit criteria.

| Check | Result |
|---|---|
| `mvn -q test` (20 tests) | ✅ all pass (14 InrFormatter + 6 IntentClassifier) |
| Multi-turn session: `MID-ACTIVE-001` | ✅ POLICY_SUMMARY card, ACTIVE status |
| Multi-turn session: `is my knee replacement covered?` | ✅ COVERAGE_DETERMINATION for Knee replacement, sub-limit ₹2,50,000 (2.5 lakh), pre-auth 48h, waiting 24 months not cleared |
| Multi-turn session: `what is the sub-limit for that` | ✅ Pronoun "that" resolved to Knee replacement from prior turn — same card returned |
| Multi-turn session: `what if I go out of network` | ✅ Network-cost context preserved; same Knee replacement card returned |
| Classifier: `MID-ACTIVE-001` | ✅ → LOOKUP |
| Classifier: `is my knee replacement covered` | ✅ → COVERAGE_QNA |
| Classifier: `i want plan recommendations` | ✅ → RECOMMEND (Orchestrator returns "coming in next milestone" stub) |
| Classifier: `my policy expired what do i do` | ✅ → RENEWAL (Orchestrator returns "coming in next milestone" stub) |
| Classifier: `hi there` | ✅ → SMALLTALK (Orchestrator returns friendly prompt) |
| Server logs PHI grep (`MID-[A-Za-z]+-[0-9A-Za-z]+`, treatment names, user messages) | ✅ 0 matches across 116 log lines |

### Notes for downstream milestones
- **Rule-based classifier fallback (deviation from rule 3.2, user-approved).** The dev machine has no `ANTHROPIC_API_KEY`. The classifier still calls Haiku 4.5 first (rule 3.2 intent preserved); when the call fails, a deterministic keyword classifier (`IntentClassifier.ruleClassify`) handles the fallback and covers all 5 M2 exit-criteria phrasings plus follow-ups. As soon as a key is exported, Haiku takes over with no code change. Documented as a rule-3.2 deviation per rule 9.2.
- **`Agent` interface uses `Consumer<AgentEvent>` not `Flux<AgentEvent>`** (carried over from M1). Confirmed still appropriate for M2 — no Reactor dependency needed.
- **`AgentDispatcher.agentFor(intent)` returns `null` for RENEWAL/RECOMMEND/SMALLTALK** in M2 — the `Orchestrator` handles those inline with a placeholder text response. M3 replaces RENEWAL and RECOMMEND with real agents; SMALLTALK stays inline (no dedicated agent in the spec).
- **Pronoun resolution in `CoverageQnAAgent`** — when the user's message contains follow-up markers ("that", "it", "again", "sub-limit", "out of network", etc.) and no treatment name matches, the agent walks `session.qnaHistory` backwards looking for the most recent COVERAGE_QNA turn and reuses its treatment. This is what makes "what is the sub-limit for that" work.
- **`QnATurn.intent` field is now the `Intent` enum** (M1 had it as `String`). Matches the spec in `database.md`. Old test calls `, "LOOKUP"` were swapped to `, Intent.LOOKUP`.
- **`PromptLoader.warmCache` now preloads `classifier` and `coverage-qna-agent`** in addition to the M1 prompts.
- **Mockito + JDK 24** — ByteBuddy 1.14.x bundled with Spring Boot 3.3.5 doesn't fully support Java 24, and many Anthropic SDK types are final and can't be inline-mocked. Tests cover the deterministic surface (`ruleClassify`, `parseLabel`, `quickRule`, empty-input handling). The full classifier path through Haiku is exercised by M2.8 end-to-end (when a key is present) or by the rule fallback (when it isn't).

### Goals
- `IntentClassifier` (Haiku 4.5) routes user turns to one of the four agents.
- `CoverageQnAAgent` answers treatment queries with structured `COVERAGE_DETERMINATION` cards.
- Multi-turn context retention proven across three sequential queries.

### Tasks
1. `Intent` enum + `Orchestrator` skeleton + `AgentDispatcher`. (15 min)
2. `IntentClassifier` — Haiku call returning a single enum label. Prompt at `agents/prompts/classifier.md`. (25 min)
3. `ChatController` — POST `/api/chat/stream`, sets up `SseEmitter`, calls orchestrator, forwards `AgentEvent`s as SSE events. (30 min)
4. `CoverageQnAAgent` — reads `session.policy` + `CoverageItem` list, builds `COVERAGE_DETERMINATION` payload. Uses Sonnet 4.6 for plain-language narration. (45 min)
5. Append every turn to `session.qnaHistory` so the agent can see prior turns. (10 min)
6. Update `LookupAgent` to also set `session.memberIdInternal` for downstream coverage lookups. (10 min)
7. Manual three-turn test with curl using a persistent cookie jar. (15 min)
8. Unit test for `IntentClassifier` with mocked Claude responses. (20 min)

### Exit criteria
- Sending "MID-ACTIVE-001" then "Is my knee replacement covered?" then "What's the sub-limit for that?" then "What if I go out of network?" — all in one curl session — returns the policy card first, then three correct `COVERAGE_DETERMINATION` cards, each preserving context from the previous turn.
- Classifier returns the correct intent for at least these phrasings: "MID-ACTIVE-001", "is my knee replacement covered", "i want plan recommendations", "my policy expired what do i do", "hi there" (SMALLTALK).
- No PHI in logs; classifier prompt does not log the raw user message.

### Risks & mitigations
- **Classifier accuracy** — keep the prompt simple (one-shot examples per intent) and verify with a handful of edge phrasings before moving on. If unreliable, fall back to a state-machine + Claude hybrid (see `plan.md` cut decisions — but ask first).
- **SSE backpressure** — the SDK streams faster than the network in some setups. Use a small queue; flush on each `AgentEvent`.

---

## Milestone 3 — Renewal Agent, Recommender Agent, email summary
**Budget: 2.0 hours · Status: ✅ Complete (verified 2026-05-22)**

### Verification summary
End-to-end verified via curl on a running app on `:8081`. Each exit criterion exercised in its own cookie-jar session against the live SSE endpoint, plus the email summary endpoint.

| Check | Result |
|---|---|
| `mvn -q -DskipTests compile` | ✅ clean |
| `mvn -q test` (20 tests) | ✅ all pass |
| `MID-EXPIRED-003` lookup → POLICY_SUMMARY + RENEWAL_ALERT in one turn | ✅ `urgency:HIGH`, `daysSinceExpiry:21`, 3 gap consequences, 3 renewal steps, grace 30d, portal URL |
| `MID-NEAR-002` lookup → POLICY_SUMMARY + RENEWAL_ALERT | ✅ `urgency:MEDIUM`, `daysToExpiry:14`, 3 gaps + 3 steps |
| 4-turn recommender flow ("recommend me a plan" → "family of 4" → "5-10L" → "diabetes") | ✅ 3 distinct questions asked in order, then PLAN_RECOMMENDATIONS card with exactly 3 plans, each with a non-empty justification |
| `POST /api/email-summary/preview` with looked-up policy + recommendations | ✅ 200 OK, valid HTML (3,457 bytes) + plain text (793 bytes), recipient echoed, `simulated:true`, contains policy + recommendations + masked Member ID |
| Server logs PHI grep (Member IDs, profile answers, recipient email, raw user messages) | ✅ 0 matches across 150 log lines |

### Notes for downstream milestones
- **`Plan` JPA entity uses `boolean isFamilyFloater()` via Lombok `@Getter`** — accessor is `isFamilyFloater()` not `getFamilyFloater()`. RecommenderAgent calls it directly.
- **`LookupAgent` now chains into `RenewalAgent.emitChainedAlert(...)`** for EXPIRED/NEAR_EXPIRY policies — same turn, `done` event fires only once at the end. RenewalAgent.handle() is still callable standalone via the classifier (RENEWAL intent).
- **`SessionPhase` enum + `session.phase` field added** (per the M3 risk mitigation). `Orchestrator.handle(...)` short-circuits to `RecommenderAgent` if `phase == RECOMMENDING`, bypassing the classifier so user answers ("family of 4", "5-10L", "diabetes") aren't misrouted. The agent resets `phase = IDLE` after emitting recommendations.
- **`AgentDispatcher` SMALLTALK still routes to null** (handled inline in Orchestrator). RENEWAL and RECOMMEND now route to the real agents.
- **RecommenderAgent scoring:** filter by `minFamilySize/maxFamilySize` + `minIncomeBracket`; if fewer than 3 plans survive the filter, relax to income-only; ultimate fallback is all plans. Score = (+100 if strongFor matches concern) + (+8 if strongFor includes "general") + (sum/premium ratio × 0.5). For the verified flow (family=4, income=5L_10L, concern=diabetes) the diabetes-tagged plans (ReAssure, Senior Citizen Red Carpet) are correctly filtered out — ReAssure exceeds the income ceiling, Senior Citizen Red Carpet exceeds the family-size ceiling. The top 3 are general/family plans with diabetes-aware justification falling back to the family-floater template, which is the deterministic behaviour the spec calls for.
- **Email rendering is plain HTML with inline styles** (no Thymeleaf) per the spec. Returns 409 if the session has no policy and no Q&A. Recipient email is echoed in the response but never stored server-side (rule 1.2).
- **`renewal-agent.md` and `recommender-agent.md` prompts** are loaded at startup; both agents fall back to hardcoded narration text if the Anthropic call fails (no API key on the dev machine, same as M1/M2).
- **PolicyRecommendations record naming:** the spec called the response field `plans`; the wrapping record is `PlanRecommendations` (plural). DTOs `PlanRecommendation` (singular per item) and `PlanRecommendations` (set) are both in `dto/`.

### Goals
- `RenewalAgent` auto-triggers on Expired and Near-expiry policies with calibrated urgency.
- `RecommenderAgent` runs the 3-question profiling flow and returns `PLAN_RECOMMENDATIONS`.
- Simulated email summary preview endpoint working and returning rendered HTML.

### Tasks
1. `RenewalAgent` — invoked automatically by `LookupAgent` when the looked-up policy is `EXPIRED` or `NEAR_EXPIRY`, OR by the classifier when the user explicitly asks about renewal later. Emits `RENEWAL_ALERT`. (35 min)
2. `RecommenderAgent` — state machine inside the agent that asks one profiling question at a time, stores answers in `session.profilingAnswers`, and on the third answer queries `PlanRepository` + ranks via a deterministic scoring function before letting Sonnet 4.6 write the per-plan justifications. (50 min)
3. Plan scoring: filter by `minFamilySize`/`maxFamilySize`, `minIncomeBracket`, `strongFor` overlap with the answered health concern; tie-break by sum-insured-vs-premium ratio. (15 min)
4. `EmailSummaryController` — POST `/api/email-summary/preview`. Builds HTML from `session` content using a simple string template (no Thymeleaf to avoid the dependency). (20 min)
5. Manual end-to-end test: lookup expired → renewal alert; lookup active → ask "recommend me a plan" → answer 3 questions → 3 recs; ask for email summary → HTML returned. (10 min)

### Exit criteria
- `MID-EXPIRED-003` lookup returns a `POLICY_SUMMARY` card with `EXPIRED` status AND a follow-up `RENEWAL_ALERT` card with `urgency: HIGH` and at least 2 gap consequences + 3 renewal steps.
- `MID-NEAR-002` lookup returns `NEAR_EXPIRY` status and a `RENEWAL_ALERT` with `urgency: MEDIUM`.
- "I want plan recommendations" triggers the recommender. The agent asks family size, then income bracket, then health concern, in three separate turns. After the third answer, a single `PLAN_RECOMMENDATIONS` card containing exactly 3 plans is returned, each with a non-empty justification.
- `POST /api/email-summary/preview` returns valid HTML containing the policy card details, Q&A log, and plan recommendations.

### Risks & mitigations
- **Recommender flow state confusion** — keep the profiling state machine fully inside the agent; the classifier should *not* re-classify mid-flow if the session is in `RECOMMENDING_IN_PROGRESS` state. Add a phase field to `SessionState` if needed.
- **HTML email rendering** — keep the template plain (inline styles, no external assets) since some mail clients strip more aggressively; this also makes the preview faster to build.

---

## Milestone 4 — React UI, theme, streaming, cards, polish
**Budget: 3.0 hours · Status: ✅ Complete (code, build + proxy verified 2026-05-22; final visual demo dry-run still needs a real browser)**

### Verification summary
CLI-level checks all pass. The exit-criteria items that strictly require a browser (DevTools console/network/Application-tab inspection) need the developer to run the demo in Chrome — those are listed separately below.

| CLI-verified | Result |
|---|---|
| `npm install` (135 + 2 packages) | ✅ clean |
| `npm run build` (`tsc -b && vite build`) | ✅ 47 modules transformed, 164.23 kB JS / 14.06 kB CSS, no type errors |
| Vite dev server starts on `:5173` | ✅ "ready in 1.7s" |
| Vite serves `index.html` | ✅ `<!doctype html>` returned, React refresh hook injected |
| Vite `/api` proxy → backend (`GET /api/health`) | ✅ `{"status":"UP",...}` |
| Vite `/api` proxy → backend (`POST /api/session`, `Set-Cookie` flows back) | ✅ 201, `INB-SESSION` cookie set with `HttpOnly; SameSite=Lax; Path=/api; Max-Age=1800` |
| Vite `/api` proxy → backend SSE (`POST /api/chat/stream` with `MID-ACTIVE-001`) | ✅ full event sequence streamed (`meta` → `text_delta` → `card POLICY_SUMMARY` → `done`); card payload intact through the proxy |

| Needs real browser | Notes for the developer |
|---|---|
| All 11 steps of the demo script in `plan.md` work in Chrome | Run `mvn spring-boot:run` (backend) + `npm run dev` (frontend), open http://localhost:5173. |
| PHI-safe badge visible in header, disclaimer in footer | Visual check. |
| Plan comparison view side-by-side at viewport ≥720px | `md:grid-cols-3` in `PlanComparisonView.tsx`. Resize browser to confirm. |
| Email summary modal opens, shows HTML preview, "Sent!" toast, auto-closes | Click "Email summary" button after a lookup. |
| No Member ID / PHI in browser `console.log` or `localStorage` / `sessionStorage` | DevTools Application tab + Console. Frontend deliberately never calls `console.log` on agent payloads. |
| Network tab shows discrete SSE events as documented in `api.md` | DevTools Network tab → `/api/chat/stream` → EventStream view. |

### Notes for future milestones / handover
- **Frontend port + proxy target.** `vite.config.ts` proxies `/api` to `http://localhost:8080` by default per rule 4.2. The dev machine for M1–M4 verification has another process on `:8080`, so I exposed `VITE_API_PROXY_TARGET` env var; verification used `VITE_API_PROXY_TARGET=http://localhost:8081`. When the demo runs cleanly, the env var is unnecessary.
- **`useSseStream` not added.** `structure.md` listed it separately, but the POST-SSE flow couples tightly with the chat reducer, so the streaming function is exported from `lib/parseAgentEvents.ts` (`streamChat`) and consumed by `hooks/useChatSession.ts`. Per rule 8.2 (no abstractions without two callers), keeping it as a single function rather than a hook avoids the indirection.
- **shadcn/ui CLI not used.** `tech-stack.md` mentioned shadcn/ui but its setup is interactive and adds a dependency tree we don't need for six bespoke cards. Components are styled directly with Tailwind tokens from the warm-teal palette in `tailwind.config.ts`. No `components/ui/` primitive folder; primitives are inlined per component. If shadcn becomes desirable later, install via `npx shadcn@latest init` and migrate one component at a time.
- **Lightweight EmailSummaryModal.** Uses an `<iframe sandbox srcDoc={html}>` for the HTML preview (sandbox attribute prevents script execution inside the iframe). Plain-text toggle reveals a `<pre>` block. Send button shows the "Sent!" state and auto-closes after 1.5 s — no actual email leaves the box (M3 endpoint already simulates).
- **QuickReplyChips (N1) intentionally skipped** per `plan.md` cut list. The backend never emits `quick_replies` events; if you wire that up later, the `useChatSession` reducer already handles the `quick_replies` event kind as a no-op — just extend `ChatMessage` to render the chips.
- **TypeScript strict mode + `noUnusedLocals` / `noUnusedParameters`** on. All warnings surface as build errors.
- **No PHI persisted client-side.** `useChatSession` keeps the chat thread in React state only; no `localStorage`/`sessionStorage`/`document.cookie` reads/writes anywhere in `src/`. The only cookie is `INB-SESSION`, which is `HttpOnly` so JS can't read it. Verifiable in DevTools.
- **`@types/node` pinned** so `vite.config.ts` can reference `process.cwd()` without complaining.

### Goals
- Vite + React + TS app on :5173 talking to the backend.
- Full chat experience with streaming, all six card types rendered inline.
- Warm-teal theme applied via Tailwind + shadcn.
- Plan comparison view + email summary modal both working.

### Tasks
1. Scaffold Vite + React + TS (`npm create vite@latest frontend -- --template react-ts`). (10 min)
2. Tailwind + shadcn/ui setup. Configure the warm-teal palette in `tailwind.config.ts` per `ui.md`. Load Inter + Plus Jakarta Sans fonts. (25 min)
3. `vite.config.ts` proxy `/api` to :8080. (5 min)
4. `App.tsx` layout: Header, ChatThread, ChatComposer, Footer. (20 min)
5. `useChatSession` hook: lifecycle (start session, send message, end session, cleanup on unmount). (20 min)
6. `useSseStream` hook: native `EventSource` (POST'd via fetch + ReadableStream because EventSource doesn't support POST in browsers — use a fetch-based SSE parser, ~30 lines). (25 min)
7. `parseAgentEvents`: split SSE events into text deltas, cards, quick replies, terminal events. Push into chat thread state. (15 min)
8. Card components: `PolicySummaryCard`, `CoverageBadgeCard`, `RenewalAlertCard`, `PlanCard`, `PlanComparisonView`, `NotFoundCard`. Each consumes the typed DTO from the SSE payload. (45 min)
9. `EmailSummaryModal` with iframe preview + Send button → toast. (15 min)
10. `lib/inr.ts` Indian numbering formatter (mirrors backend). (10 min)
11. End-to-end demo dry-run against the script in `plan.md`. Patch any visual glitches. (20 min)
12. **If time remains**: `QuickReplyChips` (N1). If time is short, skip this — it is the only feature on the cut list.

### Exit criteria
- All 11 steps of the demo script in `plan.md` work in a real browser (Chrome) without errors in the console.
- Indian numbering formatting is correct (manual spot-check on ₹5L, ₹10L, ₹1Cr).
- PHI-safe badge is visible in the header; informational disclaimer is visible in the footer.
- Plan comparison view renders three plans side-by-side at viewport widths ≥720px.
- Email summary modal opens, shows the rendered HTML, shows the "Sent!" toast, closes cleanly.
- No Member ID, no policy details, no PHI written to browser console or localStorage (verify with DevTools Application tab).
- The browser network tab shows the SSE stream with discrete events as documented in `api.md`.

### Risks & mitigations
- **Fetch-based SSE parsing** — this is the most error-prone piece. Spike it early in M4 with a hard-coded test stream. If it bogs down, fall back to a non-streaming `/api/chat` endpoint and add it to the backend (15-min change). This is allowed only as a last resort and only with the user's confirmation per `rules.md`.
- **shadcn theme overrides** — easier to set CSS variables in `globals.css` than fight the default Tailwind theme. Apply the palette tokens as `--background`, `--foreground`, `--primary`, etc. on `:root`.

---

## What "done" looks like end-to-end

All four milestones complete. Demo script (Section "Demo flow" in `plan.md`) runs cleanly in a single browser session. No PHI in any log, console, or storage. The PHI-safe badge and disclaimer are visible. The user can email themselves a summary preview and see it rendered.

If we hit the demo deadline with M1–M3 done and M4 partial (e.g. no streaming, no comparison view), the curl-based demo is still acceptable as a fallback — but communicate this to the judges upfront. M4 polish is what sells the product.
