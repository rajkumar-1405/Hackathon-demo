# Insurance Navigator Bot — Claude Boot Instructions

This file is read first when working on this project. It tells you what we're building, the rules you must follow, and where to look for details.

## What we're building

A conversational AI bot that lets patients in India look up their health-insurance policy by Member ID, ask multi-turn questions about treatment coverage in plain language, get renewal guidance when expired, and receive personalised plan recommendations — all in Indian Rupees, all PHI-safe.

This is a **1-day hackathon PoC** for the SEG Savant Rally Hackathon 2026 — edition 6. Demo runs locally on the developer's laptop.

## Architecture (one-line summary)

React (Vite) SPA on :5173 talks to a Spring Boot REST API on :8080. The backend runs an **explicit multi-agent orchestrator**: a Haiku 4.5 classifier routes each user turn to one of four Sonnet 4.6 agents — `LookupAgent`, `CoverageQnAAgent`, `RenewalAgent`, `RecommenderAgent`. Session state lives in an in-memory `ConcurrentHashMap` keyed by an HttpOnly cookie. Insurer data is mocked in JSON and seeded into H2 on startup. Responses stream to the browser over Server-Sent Events.

## Where to find what

| Question | File |
|---|---|
| What does this app do? Goals? Features? | `plan.md` |
| What technology and why? | `tech-stack.md` |
| Folder layout, where each file goes | `structure.md` |
| REST endpoints with request/response shapes | `api.md` |
| H2 schema, DTOs, session model | `database.md` |
| Pages, components, theme tokens, colours | `ui.md` |
| Build order and time budget | `milestones.md` |
| Hard rules (read these every time) | `rules.md` |

**Always read `rules.md` before generating code.** The rules in there are non-negotiable.

## Current status

| Milestone | State |
|---|---|
| M0 — Specification & planning (this folder) | Complete |
| M1 — Backend scaffold, data seed, Lookup Agent | ✅ Complete (2026-05-22) |
| M2 — Orchestrator, classifier, Coverage Q&A Agent | ✅ Complete (2026-05-22) |
| M3 — Renewal Agent, Recommender Agent, email summary | ✅ Complete (2026-05-22) |
| M4 — React UI, theme, streaming, cards, polish | ✅ Complete code + CLI checks (2026-05-22); browser dry-run pending |

When you finish a milestone, update this table and the corresponding section in `milestones.md`.

## Working approach

- **Spec first, code second.** All decisions captured in this folder were made during a Q&A session with the user. Do not deviate from them without checking back.
- **One milestone at a time.** Finish M1 end-to-end (data + lookup agent working via curl) before starting M2.
- **PHI is sacred.** Re-read the PHI rules in `rules.md` before touching anything that handles Member ID or policy data.
- **Keep it small.** This is a 1-day PoC. Resist adding abstractions, fallbacks, or features that are not in `plan.md`.
- **Demo data is hand-crafted.** Three policies (Active / Expired / Near-expiry) and eight plans across real Indian insurer brands with fictional plan details. See `database.md` for the schema and `structure.md` for where the seed JSON lives.

## Demo success criteria

A judge can, in a single browser session, see:

1. Three Member ID lookups demonstrating Active, Expired, and Not-Found states.
2. A rich policy summary card in Indian Rupee formatting for the Active policy.
3. At least three multi-turn coverage questions answered with retained policy context, each returning a Covered/Not-Covered badge with sub-limit, pre-auth, and waiting-period information.
4. An expiry alert with calibrated urgency and concrete renewal steps.
5. A three-question profiling flow that returns three ranked plan recommendations with premiums and per-plan justifications.
6. An optional simulated email summary preview at end of session.
7. A persistent PHI-safe badge in the header and an informational disclaimer in the footer.
