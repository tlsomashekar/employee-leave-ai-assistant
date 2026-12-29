# Employee Leave AI Assistant

[![CI](https://github.com/tlsomashekar/employee-leave-ai-assistant/actions/workflows/ci.yml/badge.svg)](https://github.com/tlsomashekar/employee-leave-ai-assistant/actions/workflows/ci.yml)

A Java learning project that answers employee leave questions using **Spring AI, Gemini, RAG, tool calling, and an MCP server**. It includes structured extraction, local tools, policy retrieval, and a remote balance capability.

**Example:** “Can John take annual leave from 2026-11-10 to 2026-11-12?” The local assessment endpoint can ask tools for his balance, company rules, and weekday count, then explain the result. It does not book or approve leave.

## Documentation

- **[Learning handbook](https://github.com/tlsomashekar/Handbook-ai/blob/main/docs/LEARNING-HANDBOOK.md):** concepts, architecture diagrams, code navigation, tradeoffs, interview questions, and a 15-minute revision route.
- **[Learning roadmap](https://github.com/tlsomashekar/Handbook-ai/blob/main/docs/ROADMAP.md):** ten milestones, exercises, completion criteria, and portfolio evidence.
- **[Session log](https://github.com/tlsomashekar/Handbook-ai/blob/main/docs/SESSION-LOG.md):** what has actually been done, session by session, with commit evidence.
- **[Experiment log](https://github.com/tlsomashekar/Handbook-ai/blob/main/docs/EXPERIMENTS.md):** recorded hypotheses, cases, observed results, and lessons.
- **[Companion MCP client](https://github.com/tlsomashekar/employee-leave-mcp-client):** consumes the server’s balance tool from a separate application.

## What is implemented

| Use case | Endpoint | Pattern |
| --- | --- | --- |
| Ask a general question | `GET /ai?message=...` | Model call |
| Extract employee, leave type, dates, and reason | `GET /leave?message=...` | Structured output to a Java record |
| Ask for an employee’s balance | `GET /leave-balance?message=...` | Local tool calling |
| Explain a leave assessment | `POST /leave-assessment` | Multiple local tools |
| Ask about demo policies | `GET /knowledge/ask?question=...` | RAG with an in-memory vector store |
| Discover and invoke a balance tool remotely | MCP Streamable HTTP | `@McpTool` server |

```mermaid
flowchart LR
    User[API caller] --> API[Leave assistant :8080]
    API <--> Model[Gemini]
    API --> Local[Local tool adapters]
    Local --> Data[Demo balances and calendar rules]
    API --> RAG[Policy retrieval]
    RAG --> Store[In-memory vector store]
    Client[Companion client :8081] --> MCP[MCP balance tool]
    MCP --> Fixture[Separate balance fixture]
```

The separate balance fixture is a current limitation. Sharing services between local and MCP adapters is a planned exercise.

## Run locally

Stack: Java 21, Spring Boot 4.1.1, Spring AI 2.1.1, Google GenAI, Spring MVC, Springdoc.

PowerShell, from this repository:

```powershell
$env:GEMINI_API_KEY = "your-api-key"
.\mvnw.cmd spring-boot:run
```

macOS/Linux:

```bash
export GEMINI_API_KEY="your-api-key"
./mvnw spring-boot:run
```

The server uses port **8080**. Startup embeds the sample policy documents, so it requires access to the embedding model and a valid key. The companion client runs on **8081**; start this application first. Open [Swagger UI](http://localhost:8080/swagger-ui/index.html) to try the HTTP endpoints.

```powershell
Invoke-RestMethod 'http://localhost:8080/leave-balance?message=What%20is%20John%27s%20leave%20balance%3F'

$body = @{ message = 'Can John take annual leave from 2026-11-10 to 2026-11-12?' } | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri 'http://localhost:8080/leave-assessment' -ContentType 'application/json' -Body $body

Invoke-RestMethod 'http://localhost:8080/knowledge/ask?question=How%20many%20days%20can%20I%20carry%20forward%3F'
```

Fixture facts: John has 12 annual days, Mary 8, Alex 15; policy documents say annual entitlement is 18 days and carry-forward is at most 5 days. Generated wording may vary. `LeaveRequest` fields are `employee`, `leaveType`, `startDate`, `endDate`, and `reason`.

## Verification and limits

**Verified 28–29 December 2026 (Session log, entries with commit evidence):**

- 6 offline unit tests cover the working-day calculator (weekday weeks, weekend-only ranges, single days, public-holiday exclusion, reversed ranges, impossible dates). They run on plain JUnit — no Spring context, no API key, no network — and pass: **Tests run: 6, Failures: 0, BUILD SUCCESS**.
- The holiday-mismatch defect (policy promised holiday exclusion; the calculator skipped only weekends) was reproduced as a failing test and fixed in `DateCalculationService` — commit `7c36643`, following failing commit `78ea9ff`. The regression test guards it.
- Services are Spring-injected (`EmployeeService` is a `@Service`; `ChatController` uses constructor injection) — commit `3392405`.
- **CI is green on GitHub Actions** for `7c36643` and `3392405` (and honestly red on `78ea9ff`, the failing-test commit — the intended red→green evidence). The badge above reflects the workflow.
- Spring AI BOM is **2.1.1** (upgraded from 2.0.1). App startup after the bump has not yet been re-verified — recorded as an open item in the session log.

Current gaps: assessment comparisons are still model-driven (typed Java eligibility is the next milestones); validation and error handling need work; balances are mocked and duplicated between local and MCP adapters; the vector store is rebuilt at startup; responses do not expose sources; memory and employee authorization are not implemented.

This is a learning project with synthetic HR data. Upcoming milestones are planned work, not completed capabilities.

```powershell
.\mvnw.cmd test
```
