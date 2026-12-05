# Current Status

## Repository state

- Branch: `main`.
- Latest recorded commits include `ffffdd9 Phase 4 Slice 1: add Note CRUD, Topic important flag, and docs`, `ce191d8 Docs: finalize Phase 1 scope and fix topic delete 204 response`, and `20e02f7 Reorganize project docs and agent instructions`.
- Uncommitted working-tree changes currently hold Phase 4 Slice 2 (`ai/` package, `GeneratedNotePayload`, `NoteValidationConstants`, AI exceptions + `GlobalExceptionHandler` mappings, `application.properties` `ai.gemini.*` defaults, unit tests, and this documentation update), plus user-owned `AGENTS.md` and `planning-rules.md`.

## What works now

### Backend

- PostgreSQL-backed user registration and login.
- BCrypt password hashing.
- JWT-based stateless authentication.
- JWT-protected, owner-scoped topic create/read/update/delete operations, including optional `important` flag (`boolean`, default `false`), `204 No Content` on delete, and `@Transactional` child-note deletion on topic delete.
- JWT-protected, owner-scoped `Note` CRUD (`POST /api/topics/{topicId}/notes`, `GET /api/topics/{topicId}/notes`, `GET /api/notes/{noteId}`, `PUT /api/notes/{noteId}`, `DELETE /api/notes/{noteId}`) storing structured fields (`title`, `summary`, `keyConcepts`, `examples`, `practiceQuestions`, optional `diagram`) and `source` (`MANUAL` / `AI`).
- `NoteGenerator` / `GeminiNoteGenerator` (`RestClient`) engine with `5s`/`20s` connect/read timeouts, bounded retries (`2`), structured JSON validation (`GeneratedNotePayload`), and `502`/`503`/`504` error mappings (not yet wired to a public controller endpoint).
- Validation and error responses for invalid input, duplicate emails, invalid credentials, missing/non-owned topics or notes, and AI failure/rate-limit/timeout exceptions.

### Frontend

- Registration and login pages.
- Session-based JWT storage in browser `sessionStorage`.
- Private topic list with create, view, edit, delete (`204`/empty-body safe), and logout actions.
- Responsive layout plus loading, empty, validation, and API-error states.
- Local Next.js rewrite proxy to Spring Boot.
- Frontend does not yet display `Topic.important` or saved `Note` records (planned for Phase 4 Slice 4).

## Verification evidence

Surefire test reports in `target/surefire-reports/` record 46 passing tests across 9 test classes (0 failures, 0 errors, 0 skipped):

- `GeminiNoteGeneratorTest`: 11 tests (`MockRestServiceServer`)
- `TopicServiceTest`: 11 tests
- `NoteServiceTest`: 8 tests
- `AuthServiceTest`: 5 tests
- `GlobalExceptionHandlerTest`: 5 tests
- `JwtAuthenticationFilterTest`: 3 tests
- `NoteFlowIntegrationTest`: 1 test (rolled back against local PostgreSQL)
- `AuthFlowIntegrationTest`: 1 test (rolled back against local PostgreSQL)
- `AistudyplatformApplicationTests`: 1 test

Frontend `npm run lint` and `npm run build` passed during Phase 3 / `api.ts` cleanup and were not rerun during Slices 1–2 because no frontend files changed.

## Incomplete and planned work

- Phase 1 remains formally narrowed: `subject` is a plain text field on `Topic`; an independent Subject model is deferred to a future phase if needed.
- Phase 4 Slices 3–4 are planned and not yet implemented: wiring `POST /api/topics/{topicId}/notes/generate` (`NoteService` + `NoteController`) and frontend Notes/`important` UI.
- No frontend automated test suite exists.
- No production CORS policy, secure HttpOnly cookie session, CSRF strategy, migration tool, Docker setup, CI pipeline, observability, or deployment configuration exists.
- No PDF, quiz, progress, RAG, agent, calendar, Moodle, caching, queue, or scaling feature is implemented.

## Next development task

Plan and implement **Phase 4 Slice 3**: wire `POST /api/topics/{topicId}/notes/generate` in `NoteService` and `NoteController` (with topic ownership check before calling `NoteGenerator`), refine `GeminiNoteGenerator` `diagram` schema nullability, and add unit and `MockMvc` integration tests.
