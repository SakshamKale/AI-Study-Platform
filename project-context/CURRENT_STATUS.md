# Current Status

## Repository state

- Branch: `main`.
- Latest recorded commits include `ce191d8 Docs: finalize Phase 1 scope and fix topic delete 204 response`, `20e02f7 Reorganize project docs and agent instructions`, and `6737fa9 Document Phase 3 frontend integration`.
- Uncommitted working-tree changes currently hold Phase 4 Slice 1 (`Note` entity/repository/service/controller/DTOs/exception, `Topic.important`, child-note cleanup on topic delete, unit/integration tests, and documentation updates).

## What works now

### Backend

- PostgreSQL-backed user registration and login.
- BCrypt password hashing.
- JWT-based stateless authentication.
- JWT-protected, owner-scoped topic create/read/update/delete operations, including optional `important` flag (`boolean`, default `false`), `204 No Content` on delete, and `@Transactional` child-note deletion on topic delete.
- JWT-protected, owner-scoped `Note` CRUD (`POST /api/topics/{topicId}/notes`, `GET /api/topics/{topicId}/notes`, `GET /api/notes/{noteId}`, `PUT /api/notes/{noteId}`, `DELETE /api/notes/{noteId}`) storing structured fields (`title`, `summary`, `keyConcepts`, `examples`, `practiceQuestions`, optional `diagram`) and `source` (`MANUAL` / `AI`).
- Validation and error responses for invalid input, duplicate emails, invalid credentials, and missing/non-owned topics or notes.

### Frontend

- Registration and login pages.
- Session-based JWT storage in browser `sessionStorage`.
- Private topic list with create, view, edit, delete (`204`/empty-body safe), and logout actions.
- Responsive layout plus loading, empty, validation, and API-error states.
- Local Next.js rewrite proxy to Spring Boot.
- Frontend does not yet display `Topic.important` or saved `Note` records (planned for Phase 4 Slice 4).

## Verification evidence

Surefire test reports in `target/surefire-reports/` record 32 passing tests across 8 test classes (0 failures, 0 errors, 0 skipped):

- `TopicServiceTest`: 11 tests
- `NoteServiceTest`: 8 tests
- `AuthServiceTest`: 5 tests
- `JwtAuthenticationFilterTest`: 3 tests
- `GlobalExceptionHandlerTest`: 2 tests
- `NoteFlowIntegrationTest`: 1 test (rolled back against local PostgreSQL)
- `AuthFlowIntegrationTest`: 1 test (rolled back against local PostgreSQL)
- `AistudyplatformApplicationTests`: 1 test

Frontend `npm run lint` and `npm run build` passed during Phase 3 / `api.ts` cleanup and were not rerun during Slice 1 because no frontend files changed.

## Incomplete and planned work

- Phase 1 remains formally narrowed: `subject` is a plain text field on `Topic`; an independent Subject model is deferred to a future phase if needed.
- Phase 4 Slices 2–4 are planned and not yet implemented: Gemini `RestClient` integration behind `NoteGenerator`, timeouts/retries, `POST /api/topics/{topicId}/notes/generate`, and frontend Notes/`important` UI.
- No frontend automated test suite exists.
- No production CORS policy, secure HttpOnly cookie session, CSRF strategy, migration tool, Docker setup, CI pipeline, observability, or deployment configuration exists.
- No PDF, quiz, progress, RAG, agent, calendar, Moodle, caching, queue, or scaling feature is implemented.

## Next development task

Implement **Phase 4 Slice 2**: `AiProperties`, `NoteGenerator` interface, `GeneratedNotePayload` Bean Validation, and `GeminiNoteGenerator` (`RestClient`) with explicit connect/read timeouts, bounded transient retries, `502`/`504` exception mapping, and `MockRestServiceServer` tests.
