# Hard Rules — Read Before Writing Any Code

These rules are non-negotiable. If a rule appears to conflict with a task, stop and ask the user — do not work around it.

## 1. PHI is sacred

1.1. **Never log a Member ID.** Not at INFO, DEBUG, TRACE, or any other level. Not in stack traces, not in exception messages, not in request-bind warnings. The `PhiScrubbingLogger` in `safety/` exists to enforce this — use it. If you find yourself reaching for raw SLF4J on a path that touches user input, stop.

1.2. **Never log personal data.** Patient name, email, phone, profile answers — same rule as Member ID.

1.3. **Never persist a Member ID to disk.** H2 is in-memory only (`jdbc:h2:mem:`) and contains the *insurer's* seed data, not the user's lookup. The user's looked-up policy lives only in `SessionState` in memory. No file writes, no DB writes, no caches on disk.

1.4. **Never put PHI in browser storage.** No `localStorage`, no `sessionStorage`, no `IndexedDB`, no `document.cookie` writes from JS. The only cookie is `INB-SESSION` and it is set HttpOnly by the server, never read by JS.

1.5. **Never echo a raw Member ID in responses.** The `PolicySummaryCard` carries a `memberIdMasked` field (e.g. `MID-•••-001`), never the raw ID. Errors never include the user's input.

1.6. **Never send PHI to a third party other than Anthropic.** No analytics, no error reporting, no telemetry. If a library tries to phone home (e.g. a dev-mode banner), disable it.

1.7. **Wipe sessions on TTL or explicit end.** `SessionSweeper` evicts every 5 minutes; `DELETE /api/session` wipes immediately. The session map must never grow unbounded.

## 2. Money formatting

2.1. **All rupee amounts use Indian numbering with lakhs/crores.** ₹500000 → `₹5,00,000 (5 lakh)`. ₹10000000 → `₹1,00,00,000 (1 crore)`. Never `₹500,000` and never bare digits.

2.2. **There is one formatter on each side.** `format/InrFormatter.java` on the backend, `lib/inr.ts` on the frontend. Both implement the same rules. Do not invent a third.

2.3. **Send formatted strings, not just raw numbers, on the wire.** API payloads include both `sumInsuredInr: 500000` and `sumInsuredFormatted: "₹5,00,000 (5 lakh)"` (see `api.md`). The UI prefers the formatted string for display; the raw number is for sorting or calculation only.

## 3. Claude integration

3.1. **API key comes from `ANTHROPIC_API_KEY` only.** Read via `@Value("${anthropic.api.key}")`. Never hardcoded, never in a property file checked into git, never logged.

3.2. **Sonnet 4.6 for all four agents** (`claude-sonnet-4-6`). **Haiku 4.5 for the classifier** (`claude-haiku-4-5-20251001`). Do not swap models without checking back.

3.3. **Stream agent responses.** Use the Anthropic Java SDK's native streaming subscription and forward tokens to the browser via `SseEmitter`. The classifier call is non-streaming (single-label output).

3.4. **Agent system prompts live in `agents/prompts/*.md`** as classpath resources. Load them once at startup. Do not inline multi-line prompts in Java code.

3.5. **Never put the entire plan catalogue in every prompt.** The Recommender Agent receives a filtered shortlist (matching family size and income bracket) so the prompt stays small. Same principle for coverage: the Q&A Agent receives only the looked-up policy's coverage items.

3.6. **Tool use / structured output**: when an agent must return a card, the prompt instructs Claude to emit a fenced JSON block. The Java side parses that block into the appropriate DTO. Do not try to parse the free-text part as structured data.

## 4. Architecture

4.1. **Stick to the agreed multi-agent design.** Haiku classifier → dispatcher → one of four Sonnet agents. Do not introduce additional agents, do not collapse to a single mega-prompt, do not bypass the classifier for "quick" rules without checking with the user.

4.2. **Backend on :8080, frontend dev on :5173.** Do not change ports. CORS is configured only for those origins.

4.3. **Session ID cookie is `INB-SESSION`, HttpOnly, SameSite=Lax, Path=/api.** Do not change the name or attributes.

4.4. **Session TTL is 30 minutes idle.** Sweep runs every 5 minutes. Do not change either.

4.5. **No file persistence.** No `application.properties` lines like `spring.datasource.url=jdbc:h2:file:...`. No log file appenders writing PHI. The only file outputs are dev-mode `target/` artifacts.

## 5. Data

5.1. **Insurer brand names are real.** HDFC Ergo, Star Health, Niva Bupa, Care Health, ICICI Lombard, Tata AIG. Plan names and amounts are fictional. Do not invent fake insurer brands; do not claim our fictional details are real product data.

5.2. **Three policies, eight plans — no more.** Adding more demo data is out of scope for the PoC. If you find yourself wanting "just one more policy", stop and check.

5.3. **The seed files at `src/main/resources/data/` are the source of truth.** Do not duplicate the data into Java constants.

## 6. UI

6.1. **PHI-safe badge in the header at all times.** Cannot be hidden, cannot be dismissed.

6.2. **Disclaimer footer at all times.** "Informational only. Verify with your insurer before treatment decisions." Cannot be hidden.

6.3. **Use the warm-teal palette in `ui.md`.** No off-palette colours, no off-brand additions.

6.4. **Cards render inline inside bot messages, not as separate top-level elements.** This preserves the conversational flow.

## 7. Scope

7.1. **Must-haves are non-negotiable.** All four agents must work end-to-end before any nice-to-have is started.

7.2. **The only feature on the cut list is quick-reply chips (N1).** Drop them first if time runs short. The next concession — downgrading the comparison view to stacked cards — requires explicit user confirmation per `plan.md`.

7.3. **Out-of-scope items stay out of scope.** No authentication, no persistent storage, no real email sending, no mobile native, no Hindi support, no hospital-network lookup beyond what is per-plan. See `plan.md` § Non-goals.

## 8. Code style

8.1. **One milestone at a time.** Finish all M*N* exit criteria before starting M*N+1*. See `milestones.md`.

8.2. **No abstractions without two concrete callers.** If only one place uses something, inline it.

8.3. **No defensive code for impossible states.** Internal data is trusted. Validate only at the boundary (`/api/*` request DTOs and Anthropic responses).

8.4. **Default to no comments.** Only add a comment if it explains a non-obvious *why* — e.g. why we mask a Member ID before logging, or why the renewal date placeholder is substituted at startup.

8.5. **Prefer editing over creating.** Do not add new files unless `structure.md` lists them.

## 9. When in doubt

9.1. **Read the relevant spec file first.** `plan.md`, `api.md`, `database.md`, `ui.md`, `tech-stack.md` are authoritative. They were agreed during the spec Q&A.

9.2. **If a rule conflicts with what you need to do, stop and ask the user.** Do not work around a rule. Do not "temporarily" violate one.

9.3. **If the spec is silent or ambiguous, ask.** Do not guess and proceed silently. A 30-second clarification beats an hour of rework.
