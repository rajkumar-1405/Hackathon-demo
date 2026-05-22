# REST API — Insurance Navigator Bot

All endpoints are served by the Spring Boot backend on `http://localhost:8080`. The Vite dev server proxies `/api/*` from `http://localhost:5173`.

## Common conventions

- **Base path**: `/api`
- **Content type**: `application/json` for request and non-streaming response bodies. `text/event-stream` for the chat endpoint.
- **Session**: an HttpOnly cookie named `INB-SESSION` is set by `POST /api/session` and sent automatically by the browser on all subsequent requests. The server validates the cookie's existence on every endpoint except `/api/session` and `/api/health`.
- **CORS**: `http://localhost:5173` is the only allowed origin in dev. Credentials enabled so the session cookie flows.
- **Errors**: every error body is a `PHI-scrubbed` `ErrorResponse` JSON `{ "error": string, "code": string, "requestId": string }`. Member IDs and any free-text user input are never echoed back in errors.

## Endpoint summary

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/session` | Start a new session; sets `INB-SESSION` cookie |
| DELETE | `/api/session` | End the current session; clears server state and cookie |
| POST | `/api/chat/stream` | Send a user message; returns an SSE stream of agent events |
| POST | `/api/email-summary/preview` | Returns the rendered session summary as HTML + plain text (simulated send) |
| GET | `/api/health` | Liveness check |
| GET | `/api/demo/sample-ids` | (Dev only) Returns the seed Member IDs for the demo |

---

## POST /api/session

Initialise a new session. Generates an opaque session ID, creates a `SessionState`, and sets the `INB-SESSION` cookie.

### Request
```json
{}
```

### Response — 201 Created
Headers:
```
Set-Cookie: INB-SESSION=<opaque-id>; HttpOnly; SameSite=Lax; Path=/api; Max-Age=1800
```
Body:
```json
{
  "welcome": "Hi! I'm your Insurance Navigator. Enter your Member ID to view your policy, or ask me to recommend a plan.",
  "sessionTtlSeconds": 1800
}
```

### Errors
- 500 — internal failure to allocate session.

---

## DELETE /api/session

End the current session. Wipes the `SessionState` from the in-memory store and instructs the browser to drop the cookie.

### Request
No body. Requires the `INB-SESSION` cookie.

### Response — 204 No Content
Headers:
```
Set-Cookie: INB-SESSION=; Max-Age=0; Path=/api
```

### Errors
- 401 — missing or unknown session cookie.

---

## POST /api/chat/stream

The main interaction endpoint. The orchestrator classifies the user's message, routes it to one of the four agents, and streams the agent's response back as Server-Sent Events.

### Request
Requires the `INB-SESSION` cookie.
```json
{
  "message": "Is my knee replacement covered?"
}
```

### Response — 200 OK
Content-Type: `text/event-stream`

The stream emits a sequence of `AgentEvent` records. Each event has a `type` discriminator. The client appends `text_delta` events into the live message bubble and renders any structured `card` events as inline cards.

#### Event types

##### `meta` — emitted first
```
event: meta
data: { "intent": "COVERAGE_QNA", "agent": "CoverageQnAAgent" }
```

##### `text_delta` — incremental token text
```
event: text_delta
data: { "text": "Yes — knee replacement is covered." }
```

##### `card` — structured payload to render as an inline card
Payload shapes (see `database.md` for full DTOs):

Policy summary card:
```
event: card
data: {
  "type": "POLICY_SUMMARY",
  "payload": {
    "memberIdMasked": "MID-•••-001",
    "planName": "HDFC Ergo Optima Secure",
    "insurer": "HDFC Ergo",
    "sumInsuredInr": 500000,
    "sumInsuredFormatted": "₹5,00,000 (5 lakh)",
    "validityStart": "2025-04-01",
    "validityEnd": "2026-03-31",
    "premiumInr": 14500,
    "premiumFormatted": "₹14,500",
    "networkHospitalsCount": 10000,
    "coveredCategories": ["Hospitalisation", "Day-care", "Ambulance", "Maternity"],
    "status": "ACTIVE"
  }
}
```

Coverage determination card:
```
event: card
data: {
  "type": "COVERAGE_DETERMINATION",
  "payload": {
    "treatment": "Knee replacement",
    "covered": true,
    "subLimitInr": 250000,
    "subLimitFormatted": "₹2,50,000 (2.5 lakh)",
    "preAuthRequired": true,
    "preAuthLeadHours": 48,
    "waitingPeriodMonths": 24,
    "waitingPeriodCleared": true,
    "networkOnly": false,
    "inNetworkNote": "Cashless at network hospitals — no upfront payment.",
    "outOfNetworkNote": "Reimbursement after discharge — keep all bills."
  }
}
```

Renewal alert card:
```
event: card
data: {
  "type": "RENEWAL_ALERT",
  "payload": {
    "urgency": "HIGH",
    "daysSinceExpiry": 14,
    "daysToExpiry": null,
    "gapConsequences": [
      "No cashless cover at network hospitals.",
      "Existing waiting periods may restart on a new policy."
    ],
    "renewalSteps": [
      "Log in at portal.hdfcergo.com/renew",
      "Verify pre-policy KYC documents",
      "Pay renewal premium within the grace window"
    ],
    "gracePeriodDays": 30,
    "renewalPortalUrl": "https://portal.hdfcergo.com/renew"
  }
}
```

Plan recommendation set:
```
event: card
data: {
  "type": "PLAN_RECOMMENDATIONS",
  "payload": {
    "plans": [
      {
        "rank": 1,
        "planName": "Star Comprehensive Family",
        "insurer": "Star Health",
        "annualPremiumInr": 22000,
        "annualPremiumFormatted": "₹22,000",
        "sumInsuredInr": 1000000,
        "sumInsuredFormatted": "₹10,00,000 (10 lakh)",
        "keyFeatures": ["Maternity covered after 24 months", "Daycare 540+ procedures", "No room-rent cap"],
        "justification": "Best maternity sub-limit for your stated family-planning concern."
      },
      { "rank": 2, "...": "..." },
      { "rank": 3, "...": "..." }
    ]
  }
}
```

Not-found card:
```
event: card
data: {
  "type": "NOT_FOUND",
  "payload": {
    "message": "We couldn't find a policy for that Member ID.",
    "supportPhone": "1800-XXX-XXXX",
    "supportEmail": "support@example.com",
    "suggestion": "Would you like me to recommend a plan instead?"
  }
}
```

##### `quick_replies` — suggested follow-up prompts (N1; emitted only if feature enabled)
```
event: quick_replies
data: { "replies": ["What's the sub-limit?", "Is pre-auth needed?", "Show me plans"] }
```

##### `done` — terminal event
```
event: done
data: { "endTurn": true }
```

##### `error` — terminal event on failure
```
event: error
data: { "error": "Unable to reach the policy service. Please try again.", "code": "AGENT_ERROR" }
```

### Errors
- 400 — missing or empty `message` field.
- 401 — missing or unknown session cookie.
- 429 — Anthropic rate limit hit; the SSE stream emits an `error` event and closes.

---

## POST /api/email-summary/preview

Builds an HTML and plain-text rendering of the current session (policy card, Q&A log, plan recommendations) and returns it for preview in a modal. **Nothing is actually sent.**

### Request
Requires the `INB-SESSION` cookie.
```json
{
  "recipientEmail": "patient@example.com"
}
```
The recipient email is **not stored** server-side; it's echoed back in the response purely so the modal can show "Sent to patient@example.com".

### Response — 200 OK
```json
{
  "html": "<!doctype html><html>...rendered summary...</html>",
  "plainText": "INSURANCE NAVIGATOR — SESSION SUMMARY\n\nPolicy: HDFC Ergo Optima Secure\n...",
  "recipient": "patient@example.com",
  "simulated": true,
  "note": "Preview only — no email was sent."
}
```

### Errors
- 400 — invalid email format.
- 401 — missing or unknown session cookie.
- 409 — session has no content to summarise yet (no policy looked up, no Q&A, no recommendations).

---

## GET /api/health

### Request
No auth, no cookie required.

### Response — 200 OK
```json
{ "status": "UP", "uptimeSeconds": 482 }
```

---

## GET /api/demo/sample-ids

Dev convenience endpoint. Returns the seed Member IDs and a one-line description of each so the demo operator can copy-paste during a run. **Disabled when `spring.profiles.active=production`** (not used for this hackathon but the toggle is in place).

### Response — 200 OK
```json
{
  "sampleIds": [
    { "memberId": "MID-ACTIVE-001",   "description": "HDFC Ergo Optima Secure — Active, ₹5L sum insured" },
    { "memberId": "MID-NEAR-002",     "description": "Star Family Health — expires in 14 days" },
    { "memberId": "MID-EXPIRED-003",  "description": "Niva Bupa ReAssure — expired 21 days ago" }
  ]
}
```

---

## SSE event flow — illustrated example

A user enters `MID-ACTIVE-001`. Frontend POSTs to `/api/chat/stream` with the message. The orchestrator runs the Haiku classifier → `LOOKUP` intent → invokes `LookupAgent`. The agent streams the following events:

```
event: meta
data: {"intent":"LOOKUP","agent":"LookupAgent"}

event: text_delta
data: {"text":"I found your policy. Here are the details:"}

event: card
data: {"type":"POLICY_SUMMARY","payload":{ ...full card... }}

event: text_delta
data: {"text":"Ask me anything about what's covered — for example, hospitalisation, maternity, or a specific procedure."}

event: quick_replies
data: {"replies":["Is dental covered?","Is maternity covered?","What's the room-rent limit?"]}

event: done
data: {"endTurn":true}
```

The client maintains a running message bubble for the text deltas, renders the card inline, optionally renders the quick-reply chips below the bubble, and closes the EventSource on `done`.
