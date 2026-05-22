# Insurance Navigator Bot

A conversational AI bot that helps Indian patients understand their health-insurance policy in plain language. Look up coverage by Member ID, ask multi-turn questions about specific treatments, get renewal guidance, and receive personalised plan recommendations.

Built for the SEG Savant Rally Hackathon 2026.

## Quick start

### Prerequisites
- Java 21
- Maven 3.9+
- Node.js 20 LTS (for the frontend, M4)
- `ANTHROPIC_API_KEY` environment variable

### Run the backend
```powershell
$env:ANTHROPIC_API_KEY = "sk-ant-..."
cd backend
mvn spring-boot:run
```

Backend starts on http://localhost:8080.

### Try it
```powershell
# Health check
curl http://localhost:8080/api/health

# Start a session (saves cookie to cookies.txt)
curl -c cookies.txt -X POST http://localhost:8080/api/session

# Look up a policy via the chat endpoint
curl -b cookies.txt -X POST http://localhost:8080/api/chat/stream `
  -H "Content-Type: application/json" `
  -d '{"message":"MID-ACTIVE-001"}'

# Sample IDs to try
curl -b cookies.txt http://localhost:8080/api/demo/sample-ids
```

### Frontend (M4)
```powershell
cd frontend
npm install
npm run dev
```

Frontend starts on http://localhost:5173 and proxies `/api/*` to the backend.

## Architecture

See `.claude/CLAUDE.md` for the full project map. In short:
- React (Vite) SPA on :5173 talks to a Spring Boot REST API on :8080
- Backend uses an explicit multi-agent orchestrator: a Haiku 4.5 classifier routes each user turn to one of four Sonnet 4.6 agents (Lookup, Coverage Q&A, Renewal, Recommender)
- Session state lives in an in-memory `ConcurrentHashMap` keyed by an HttpOnly cookie
- Insurer data is mocked in JSON and seeded into H2 on startup
- Responses stream to the browser over Server-Sent Events

## PHI safety

Member IDs and personal data are treated as Protected Health Information. They are never logged, never written to disk, and never put in browser storage. Sessions live in-memory only and are wiped on TTL (30 min) or explicit end.

See `.claude/rules.md` for the full policy.
