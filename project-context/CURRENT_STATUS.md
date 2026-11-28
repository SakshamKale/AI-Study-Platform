# Current Status

## Repository state

- Branch: `main`.
- Latest recorded commits include `23d34ea Phase 3: frontend auth and topic pages` and `6737fa9 Document Phase 3 frontend integration`.
- A documentation reorganization is currently uncommitted: legacy files under `docs/` are deleted in the working tree, while `phases/`, `project-context/`, root `AGENTS.md`, and root `CLAUDE.md` are new. These are user-owned changes and must not be removed or restored without approval.

## What works now

### Backend

- PostgreSQL-backed user registration and login.
- BCrypt password hashing.
- JWT-based stateless authentication.
- JWT-protected, owner-scoped topic create/read/update/delete operations.
- Validation and error responses for invalid input, duplicate emails, invalid credentials, and missing/non-owned topics.

### Frontend

- Registration and login pages.
- Session-based JWT storage in browser `sessionStorage`.
- Private topic list with create, view, edit, delete, and logout actions.
- Responsive layout plus loading, empty, validation, and API-error states.
- Local Next.js rewrite proxy to Spring Boot.

## Verification evidence

The preserved phase records report:

- Maven suite: 21 tests, zero failures and zero errors at the last recorded run.
- Frontend `npm run lint` and `npm run build`: passed at the last recorded run.
- Manual browser testing: registration, login, topic create/view/edit/delete, and logout were completed by the project owner.

These are historical records; this documentation update did not rerun tests.

## Incomplete and planned work

- Phase 1 is formally narrowed for now: `subject` remains a plain text field on `Topic`; an independent Subject model is deferred to a future phase if needed. Note persistence and endpoints are deferred to Phase 4 AI Notes Generation.
- No frontend automated test suite exists.
- No production CORS policy, secure HttpOnly cookie session, CSRF strategy, migration tool, Docker setup, CI pipeline, observability, or deployment configuration exists.
- No AI, PDF, quiz, progress, RAG, agent, calendar, Moodle, caching, queue, or scaling feature is implemented.

## Next development task

Choose the Phase 4 AI provider/client, then prepare the approved design for AI Notes Generation. The design must cover structured output validation, failure handling, ownership, and the new Note persistence/endpoints.
