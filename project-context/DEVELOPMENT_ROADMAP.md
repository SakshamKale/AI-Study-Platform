# Development Roadmap

The official roadmap has 20 phases, numbered 0 through 19, plus a parallel AI foundations track. The phase state below reflects repository evidence as of this documentation update.

## Current phase status

| Phase | Goal | Status | Evidence and gap |
|---|---|---|---|
| 0 | Foundation | Implemented; original evidence incomplete | Spring Boot application, Git history, Maven, PostgreSQL configuration, and working API endpoints exist. No separate preserved Phase 0 record exists. |
| 1 | Topic CRUD | Completed with formally narrowed scope | User-owned topic CRUD, DTOs, validation, exceptions, and tests exist. For now, `subject` remains text on `Topic`; an independent Subject model is deferred if needed. Note persistence and endpoints are deferred to Phase 4 AI Notes Generation. |
| 2 | Authentication and security | Completed | Registration, login, BCrypt, JWT, stateless Spring Security, user isolation, and backend tests exist. |
| 3 | React frontend | Completed for local scope | Next.js registration/login/topic screens, API integration, JWT session handling, responsive states, lint/build record, and manual browser testing are documented. |

## Product and applied AI

| Phase | Planned outcome | Status |
|---|---|---|
| 4 | Generate structured notes from topics; validate output; handle model failures | In progress (Slices 1 & 2 of 4 complete) |
| 5 | Upload PDF, extract text/topics, and let the user review results | Planned |
| 6 | Generate quizzes/flashcards and track attempts and scores | Planned |
| 7 | Answer PDF questions with retrieval, pgvector, and citations | Planned |
| 8 | Bounded Study Coach agent that drafts study plans | Planned |
| 9 | Moodle/calendar, ICS, or PDF academic-event import | Planned |

## AI reliability

| Phase | Planned outcome | Status |
|---|---|---|
| 10 | AI guardrails, threat model, attack tests in CI | Planned |
| 11 | Evaluation dataset, quality report, and regression checks | Planned |
| 12 | AI latency, token, and cost measurement and optimisation | Planned |

## Measurement and scale

| Phase | Planned outcome | Status |
|---|---|---|
| 13 | Observability: metrics, structured logs, traces, latency/error dashboard | Planned |
| 14 | Docker Compose and CI | Planned |
| 15 | Measured database performance and migrations | Planned |
| 16 | Redis caching, rate limits, and token budgets | Planned |
| 17 | Background AI jobs, retries, idempotency, and dead-letter handling | Planned |
| 18 | Multiple API instances, failure testing, and load testing | Planned |
| 19 | HTTPS deployment, backups, monitoring, alerts, and rollback practices | Planned |

## Parallel AI foundations track

Study these in manageable blocks alongside product work:

- Python, typing, packages, virtual environments, NumPy, and Pandas.
- Statistics, probability, linear algebra, ML models, datasets, and metrics.
- Neural networks, backpropagation, PyTorch, and transformer concepts.
- LLM application engineering: tokens, prompts, structured outputs, embeddings, and model selection.
- RAG engineering: parsing, chunking, retrieval, citations, and vector indexing.
- Agent engineering: tools, state, bounded planning, and workflow trade-offs.
- AI safety, evaluation, quotas, caching, observability, fallbacks, and quality monitoring.

## Recommended next step

Phase 4 Slice 1 (`Note` persistence, Note CRUD, `Topic.important`, child-note cleanup) and Slice 2 (`AiProperties`, `NoteGenerator`, `GeneratedNotePayload`, `GeminiNoteGenerator` with timeouts/retries/validation, and `502`/`503`/`504` error handling) are complete. The next step is **Phase 4 Slice 3**: wire `POST /api/topics/{topicId}/notes/generate` in `NoteService` and `NoteController` with ownership checks before AI invocation, add unit and `MockMvc` integration tests (and add `"nullable": true` for `diagram` in `GeminiNoteGenerator.responseSchema()`), before moving to Slice 4 (frontend UI).

## Architecture sequence

Use one modular monolith while it is sufficient. Add separate AI workers, dedicated vector databases, Redis, queues, read replicas, partitioning, or Kubernetes only when a measured need supports the decision.
