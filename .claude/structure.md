# Folder & File Structure

Two top-level projects under the repo root: `backend/` (Spring Boot) and `frontend/` (Vite + React). The `.claude/` folder holds the spec docs that drive the build.

```
Hackathon/
├── .claude/                              # Spec docs (this folder)
│   ├── CLAUDE.md                         # Boot instructions, milestone status
│   ├── plan.md                           # Overview, goals, features
│   ├── tech-stack.md                     # Stack with reasons
│   ├── structure.md                      # This file
│   ├── api.md                            # REST endpoints
│   ├── database.md                       # Schema, DTOs, session model
│   ├── ui.md                             # Pages, components, theme
│   ├── milestones.md                     # Build order, time budget
│   └── rules.md                          # Hard rules — read every time
│
├── README.md                             # One-page demo run instructions
├── .gitignore                            # node_modules, target/, .env, *.log
│
├── backend/                              # Spring Boot project
│   ├── pom.xml                           # Maven config, dependencies
│   ├── mvnw / mvnw.cmd                   # Maven wrapper
│   ├── .mvn/                             # Wrapper jar
│   └── src/
│       ├── main/
│       │   ├── java/com/cognizant/insurancenavigator/
│       │   │   ├── InsuranceNavigatorApplication.java     # @SpringBootApplication entrypoint
│       │   │   │
│       │   │   ├── config/
│       │   │   │   ├── AnthropicConfig.java               # Builds AnthropicClient bean from ANTHROPIC_API_KEY
│       │   │   │   ├── CorsConfig.java                    # Allows :5173 → :8080
│       │   │   │   ├── CookieConfig.java                  # INB-SESSION cookie defaults
│       │   │   │   └── DataSeedConfig.java                # @PostConstruct loader for seed JSON
│       │   │   │
│       │   │   ├── web/
│       │   │   │   ├── SessionController.java             # POST/DELETE /api/session
│       │   │   │   ├── ChatController.java                # POST /api/chat/stream (SSE)
│       │   │   │   ├── EmailSummaryController.java        # POST /api/email-summary/preview
│       │   │   │   ├── HealthController.java              # GET /api/health
│       │   │   │   └── GlobalExceptionHandler.java        # @ControllerAdvice — never leaks PHI in error bodies
│       │   │   │
│       │   │   ├── session/
│       │   │   │   ├── SessionState.java                  # POJO: sessionId, policy, qnaHistory, profilingAnswers
│       │   │   │   ├── SessionStore.java                  # ConcurrentHashMap<String, SessionState> wrapper
│       │   │   │   └── SessionSweeper.java                # @Scheduled TTL eviction
│       │   │   │
│       │   │   ├── orchestrator/
│       │   │   │   ├── Orchestrator.java                  # Entry: classify → dispatch → stream
│       │   │   │   ├── IntentClassifier.java              # Haiku 4.5 call returning enum Intent
│       │   │   │   ├── Intent.java                        # enum: LOOKUP, COVERAGE_QNA, RENEWAL, RECOMMEND, SMALLTALK
│       │   │   │   └── AgentDispatcher.java               # Maps Intent → Agent bean
│       │   │   │
│       │   │   ├── agents/
│       │   │   │   ├── Agent.java                         # interface: Flux<AgentEvent> handle(turn, session)
│       │   │   │   ├── LookupAgent.java                   # Member ID → Active/Expired/Not-Found + policy card
│       │   │   │   ├── CoverageQnAAgent.java              # Treatment query → coverage determination
│       │   │   │   ├── RenewalAgent.java                  # Expired/near-expiry guidance
│       │   │   │   ├── RecommenderAgent.java              # 3-question flow + top-3 plans
│       │   │   │   └── prompts/
│       │   │   │       ├── system-base.md                 # Shared preamble (tone, INR formatting, PHI rules)
│       │   │   │       ├── lookup-agent.md                # Lookup agent system prompt
│       │   │   │       ├── coverage-qna-agent.md          # Coverage Q&A agent system prompt
│       │   │   │       ├── renewal-agent.md               # Renewal agent system prompt
│       │   │   │       ├── recommender-agent.md           # Recommender agent system prompt
│       │   │   │       └── classifier.md                  # Haiku classifier prompt
│       │   │   │
│       │   │   ├── domain/
│       │   │   │   ├── Policy.java                        # @Entity for H2
│       │   │   │   ├── CoverageItem.java                  # @Entity per-treatment row
│       │   │   │   ├── Plan.java                          # @Entity for catalogue
│       │   │   │   ├── PolicyStatus.java                  # enum: ACTIVE, EXPIRED, NEAR_EXPIRY, NOT_FOUND
│       │   │   │   └── repository/
│       │   │   │       ├── PolicyRepository.java          # JpaRepository<Policy, String>
│       │   │   │       └── PlanRepository.java            # JpaRepository<Plan, Long>
│       │   │   │
│       │   │   ├── dto/
│       │   │   │   ├── ChatRequest.java                   # { message: string }
│       │   │   │   ├── AgentEvent.java                    # Streamed SSE event payload
│       │   │   │   ├── PolicySummaryCard.java             # Structured card payload
│       │   │   │   ├── CoverageDetermination.java         # Per-query coverage payload
│       │   │   │   ├── PlanRecommendation.java            # Per-plan rec payload
│       │   │   │   ├── EmailSummaryPreview.java           # Rendered HTML + plain text
│       │   │   │   └── ErrorResponse.java                 # PHI-scrubbed error body
│       │   │   │
│       │   │   ├── format/
│       │   │   │   ├── InrFormatter.java                  # Indian numbering: 500000 → "₹5,00,000"
│       │   │   │   └── InrFormatterTest.java              # (test) — lives in test/ tree at build time
│       │   │   │
│       │   │   └── safety/
│       │   │       ├── PhiScrubbingLogger.java            # Wraps SLF4J — drops Member ID / personal fields
│       │   │       └── PhiAware.java                      # Marker annotation for fields containing PHI
│       │   │
│       │   └── resources/
│       │       ├── application.properties                 # Port, H2 config, anthropic.api.key placeholder
│       │       ├── data/
│       │       │   ├── policies.json                      # 3 seed policies (Active/Expired/Near-expiry)
│       │       │   └── plans.json                         # 8 seed plans across real Indian insurers
│       │       └── logback-spring.xml                     # Routes logs through PhiScrubbingLogger
│       │
│       └── test/
│           └── java/com/cognizant/insurancenavigator/
│               ├── format/InrFormatterTest.java           # Indian numbering edge cases
│               ├── session/SessionStoreTest.java          # TTL eviction
│               └── orchestrator/IntentClassifierTest.java # Classifier shim (mocked Claude responses)
│
└── frontend/                             # Vite + React project
    ├── package.json                      # Dependencies, dev/build scripts
    ├── vite.config.ts                    # Dev server on :5173, /api proxy → :8080
    ├── tsconfig.json                     # Strict TypeScript
    ├── tailwind.config.ts                # Theme tokens, content paths
    ├── postcss.config.js                 # Tailwind + autoprefixer
    ├── index.html                        # Root HTML
    │
    └── src/
        ├── main.tsx                      # React entrypoint
        ├── App.tsx                       # Top-level layout: header + chat + footer
        ├── globals.css                   # Tailwind directives + CSS variables for the palette
        │
        ├── components/
        │   ├── layout/
        │   │   ├── Header.tsx            # "Know Your Cover" brand + PHI-safe badge
        │   │   └── Footer.tsx            # Informational disclaimer
        │   │
        │   ├── chat/
        │   │   ├── ChatThread.tsx        # Scrolling transcript
        │   │   ├── ChatMessage.tsx       # Single bubble (user or bot)
        │   │   ├── ChatComposer.tsx      # Input + send button + Enter handler
        │   │   ├── QuickReplyChips.tsx   # (N1, cuttable) Suggested follow-ups
        │   │   └── TypingIndicator.tsx   # Three-dot animation while streaming starts
        │   │
        │   ├── cards/
        │   │   ├── PolicySummaryCard.tsx # Plan, insurer, sum insured, validity, premium
        │   │   ├── CoverageBadgeCard.tsx # Covered/Not-Covered + sub-limit + pre-auth + waiting
        │   │   ├── RenewalAlertCard.tsx  # Urgency banner + gap consequences + steps
        │   │   ├── PlanCard.tsx          # Single plan recommendation tile
        │   │   ├── PlanComparisonView.tsx# Side-by-side table of the top-3 plans
        │   │   └── NotFoundCard.tsx      # Friendly Not-Found message with support contact
        │   │
        │   ├── modals/
        │   │   └── EmailSummaryModal.tsx # Preview of the rendered session summary
        │   │
        │   └── ui/                       # shadcn/ui primitives (Button, Card, Dialog, Badge)
        │
        ├── hooks/
        │   ├── useChatSession.ts         # Wraps session lifecycle: start, send, end
        │   └── useSseStream.ts           # EventSource hook returning incremental tokens
        │
        ├── lib/
        │   ├── api.ts                    # fetch wrappers for /api/* endpoints
        │   ├── inr.ts                    # Indian numbering formatter (mirrors backend logic)
        │   ├── types.ts                  # Shared TS types (PolicySummaryCard, CoverageDetermination, ...)
        │   └── parseAgentEvents.ts       # Splits an SSE stream into text deltas + structured card payloads
        │
        └── theme/
            ├── palette.ts                # Teal + cream tokens (mirrors tailwind.config.ts)
            └── motion.ts                 # Framer-Motion-friendly easing presets (if we add motion later)
```

## Conventions

- **Backend package root**: `com.cognizant.insurancenavigator`. All packages sit under this root.
- **Prompts as resources**: agent system prompts are `.md` files under `src/main/resources` (no — see `agents/prompts/`). They live next to the agent code so they version together; they are loaded as classpath resources at startup.
- **Seed JSON**: shipped under `src/main/resources/data/` and loaded by `DataSeedConfig` at `@PostConstruct`. No external file paths.
- **Frontend imports**: relative imports inside `src/`. No `@/` alias unless we add it to `tsconfig.json` (skip for the PoC).
- **Filenames**: `PascalCase.tsx` for React components, `camelCase.ts` for hooks/utilities, `PascalCase.java` for Java classes.
- **Test files**: Java tests mirror the package layout under `src/test/java`. Frontend has no automated tests for the PoC — testing is manual against the demo script.
