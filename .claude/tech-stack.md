# Tech Stack — Insurance Navigator Bot

Every choice below was selected during the spec Q&A. The "Why" column captures the reasoning so future decisions stay coherent with the original intent.

## Backend

| Choice | Version | Why |
|---|---|---|
| **Java** | 21 (LTS) | Modern LTS, virtual threads available if needed for SSE concurrency. |
| **Spring Boot** | 3.3.x | Most common Java web framework, batteries-included for REST + sessions + SSE. Hackathon-friendly: starters cover almost everything we need without hand-rolling configuration. |
| **Maven** | 3.9+ | Asked for and confirmed during Q&A. Widely supported, hackathon participants will have familiar tooling. |
| **Spring Web (MVC)** | bundled | REST controllers, `@RestController`, `SseEmitter` for streaming. |
| **Spring Data JPA** | bundled | Only used for the seed-on-startup data — minimal repository surface. |
| **H2 Database** | runtime | In-memory only. Seeded from `seed/policies.json` and `seed/plans.json` at app start. No file persistence — fits the PHI-safe constraint and removes any DB-setup step from the demo. |
| **Anthropic Java SDK** | latest | Official SDK. Typed message API, native streaming, ergonomic for the multi-agent orchestrator. Avoids hand-rolling JSON shaping against the Messages API. |
| **Lombok** | 1.18.x | Cuts DTO boilerplate. Optional but worth it on a 1-day timeline. |
| **Jackson** | bundled | JSON serialisation for REST and SSE payloads. |
| **JUnit 5** | bundled | Unit tests for the formatters and the classifier shim only (not for the agent prompts — those are exercised end-to-end manually during the demo dry-run). |

## Frontend

| Choice | Version | Why |
|---|---|---|
| **Node.js** | 20 LTS | Vite and modern React tooling. |
| **Vite** | 5.x | Fast dev server with HMR, minimal config, separate from the backend on :5173. Confirmed during Q&A. |
| **React** | 18.x | Standard SPA framework, suits the chat thread + inline cards pattern. |
| **TypeScript** | 5.x | Type-safe DTOs shared in spirit with the Java backend; catches silly bugs under time pressure. |
| **Tailwind CSS** | 3.x | Fast styling without writing CSS files. Pairs cleanly with the warm-teal palette in `ui.md`. |
| **shadcn/ui** | latest | Headless component primitives (Card, Dialog, Badge, Button) themed by Tailwind. Looks polished out of the box; we override the default palette to teal + cream. |
| **Lucide React** | latest | Icon set used by shadcn/ui. |
| **EventSource** (native) | — | Built-in browser API for SSE streaming. No extra dependency. |
| **clsx + tailwind-merge** | — | Conditional class composition for variant-heavy components. |

## Claude integration

| Choice | Why |
|---|---|
| **Sonnet 4.6 (`claude-sonnet-4-6`)** for agent prompts | Strong reasoning, good plain-language explanation, reliable INR formatting once instructed. Used by all four agents: Lookup, Coverage Q&A, Renewal, Recommender. |
| **Haiku 4.5 (`claude-haiku-4-5-20251001`)** for intent classifier | One short call per user turn to pick which agent runs next. Haiku is fast and cheap and the classifier output is a single label, not free prose. |
| **Tool use / structured outputs** | Where the agent must return a card or badge, the agent prompt instructs Claude to emit a JSON object inside a fenced block. The Java side parses it and renders the appropriate card. |
| **API key handling** | `ANTHROPIC_API_KEY` environment variable, read by Spring via `@Value("${anthropic.api.key}")` with a property placeholder in `application.properties`. Never hardcoded, never logged. |
| **Streaming** | Anthropic Java SDK streaming subscription on the agent calls. Tokens forwarded to the browser via `SseEmitter`. |

## State management

| Concern | Choice | Why |
|---|---|---|
| **Session state** | `ConcurrentHashMap<String, SessionState>` in a `@Component`-scoped singleton, keyed by an HttpOnly cookie named `INB-SESSION`. | Spec-confirmed. Simple, PHI-safe (in-memory, wiped on TTL or shutdown), no infra. |
| **Session TTL** | 30 minutes idle. A `@Scheduled` sweeper evicts stale entries every 5 minutes. | Bounds memory; matches the natural lifetime of a hospital-desk lookup. |
| **Cookie attributes** | `HttpOnly`, `SameSite=Lax`, `Path=/api`. `Secure` toggled off for local demo (would be on in production). | Sane defaults; the session ID is opaque so even leaking it only grants access for 30 min. |
| **Frontend state** | React `useState` + `useReducer` per chat session. No Redux. | Single-page, single-conversation app — extra state machinery would slow us down. |

## Build & run

| Tool | Purpose |
|---|---|
| **`mvn spring-boot:run`** | Starts backend on :8080. Reads `ANTHROPIC_API_KEY` from env. |
| **`npm run dev`** | Starts Vite on :5173, proxies `/api` to :8080 (configured in `vite.config.ts`). |
| **`npm run build`** | Produces a static bundle (not used for demo; local dev only). |

## What we deliberately did NOT pick (and why)

| Considered | Rejected because |
|---|---|
| Node.js / Python backend | User asked for Java specifically. |
| Plain `RestTemplate` to the Claude REST API | Anthropic Java SDK handles streaming and tool use cleanly out of the box. |
| LangChain4j | Extra learning curve for a 1-day timeline; we already have a clear multi-agent orchestrator design that doesn't need an abstraction layer. |
| Redis / Spring Session | Overkill for a demo. In-memory map is enough and aligns with the PHI-safe story (nothing persists across restarts). |
| Material UI / Chakra | shadcn/ui themed in Tailwind is faster to bend to the warm-teal palette we agreed on. |
| Real SMTP / SendGrid for email | We agreed on a simulated preview modal. Removes API keys, removes PHI leaving the box. |
| Hosted deployment | Demo runs locally. No deploy time, no cold starts, no API key in a remote env. |
