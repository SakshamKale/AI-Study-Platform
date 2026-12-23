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
| 4 | Generate structured notes from topics; validate output; handle model failures | Completed; implementation and testing are complete, including live AI generation (owner-confirmed) |
| 5 | Upload PDF, extract text/topics, and let the user review results | Implemented and automated checks pass; retry-after-refresh still needs a manual browser check |
| 6 | Generate quizzes/flashcards and track attempts and scores | Feature slices 1–5 implemented; backend/frontend automated checks pass; manual browser verification and a clean commit remain |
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

Phase 4 testing is complete (owner-confirmed). Phase 5 reliability work is implemented; its backend suite and frontend lint/build passed, with a manual retry-after-refresh browser check remaining. Phase 6 Slices 1–5 now implement manual and AI quizzes/flashcards, server scoring and attempt history, rated flashcard review history, and the topic-page tabs. On 2026-12-24, the full backend suite passed 149 tests (0 failures, 0 errors, 0 skipped); frontend lint and build also passed. The next step is manual browser verification of the Phase 5 retry flow and Phase 6 quiz/flashcard flows, followed by a clean commit for the pending work. RAG, embeddings, and pgvector remain Phase 7 work.

## Architecture sequence

Use one modular monolith while it is sufficient. Add separate AI workers, dedicated vector databases, Redis, queues, read replicas, partitioning, or Kubernetes only when a measured need supports the decision.
