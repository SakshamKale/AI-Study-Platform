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
| 5 | Upload PDF, extract text/topics, and let the user review results | Implemented; automated checks pass; retry-after-refresh manual browser verification and clean commit remain |
| 6 | Generate quizzes/flashcards and track attempts and scores | Feature slices 1–5 implemented; backend/frontend automated checks pass; manual browser verification and clean commit remain |
| 7 | Answer PDF questions with retrieval, pgvector, and citations | RAG implementation and automated checks complete; live browser/Gemini smoke test and clean commit remain |
| 8 | Bounded Study Coach agent that drafts study plans | Implemented; automated checks pass; manual browser review and clean commit remain |
| 9 | Read-only Moodle import, section and syllabus topics, and natural-language planner input | Slices 1–8 merged; later Moodle topic changes, the study workspace, complete unit headings, the study chat composer, study-workspace cleanup, and Render free-deploy prep are merged; this working tree restyles `/study` and simplifies `/study-plan`; live checks remain; eight slices in `phases/PHASE-9.md` |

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
| 14 | Docker Compose and CI | Planned. A backend Dockerfile exists for Render; Compose and CI are still absent. |
| 15 | Measured database performance and migrations | Planned |
| 16 | Redis caching, rate limits, and token budgets | Planned |
| 17 | Background AI jobs, retries, idempotency, and dead-letter handling | Planned |
| 18 | Multiple API instances, failure testing, and load testing | Planned |
| 19 | HTTPS deployment, backups, monitoring, alerts, and rollback practices | Planned. Render free-deploy files are prepared; no live deploy, backups, or monitoring exist. |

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

Phase 4 testing is complete (owner-confirmed). Phase 5 and Phase 6 implementations are in place with automated checks passing; their manual browser checks and clean commits remain. Phase 7 implements chunking, Gemini embeddings stored in pgvector, owner-scoped retrieval across all saved PDFs, Gemini-grounded answers, validated citations, and temporary `/chat` UI. Its live browser/Gemini smoke test and clean commit remain. Phase 8 implements owner-scoped study context, a validated Gemini plan draft, explicit save/list/read/delete APIs, and the `/study-plan` UI. On 2026-12-26, the full backend suite passed 196 tests and frontend lint/build passed. Phase 8 still needs manual browser review and a clean commit before closure. Phase 9 follows `phases/PHASE-9.md`: Moodle connection, course subjects, syllabus unit topics, file extraction, background import, unit study, typed planning, and a timetable image. Voice input is deferred. Slices 1 through 8 are merged. After Phase 9, the learner chooses which Moodle courses to import. A follow-up change creates syllabus topics even when a course has no teacher notes, skips non-note pages and submission URLs without an on-screen error, and generates automatic unit notes only when teacher notes were imported. Another follow-up reads practical-number and other numbered syllabus headings as topics. A further follow-up splits one-line practical syllabus text into one topic per practical. Another follow-up hides per-file Moodle "could not be imported" lines after a finished import. After Moodle import, `/study` opens a three-column workspace. Wrapped syllabus lines are rejoined so unit headings show in full. The unit chat composer stays at the bottom of the center column, with PDF upload on a plus control. This working tree restyles that workspace and simplifies `/study-plan` to hours per day, the exam date, and an optional timetable file. Phase 10 has not started.

## Architecture sequence

Use one modular monolith while it is sufficient. Add separate AI workers, dedicated vector databases, Redis, queues, read replicas, partitioning, or Kubernetes only when a measured need supports the decision.
