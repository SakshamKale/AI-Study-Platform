# Current Status

## Repository state

- Branch: `main`.
- Latest recorded commits include `a754907 slice 2`, `ffffdd9 Phase 4 Slice 1: add Note CRUD, Topic important flag, and docs`, and `ce191d8 Docs: finalize Phase 1 scope and fix topic delete 204 response`.
- Uncommitted working-tree changes currently hold Phase 4 Slice 4 frontend work, the configured Gemini model update, and safe Gemini diagnostic logging: typed note APIs, topic importance display/toggle, AI generation, structured note display, note edit/delete, and responsive styles.

## What works now

### Backend

- PostgreSQL-backed user registration and login.
- BCrypt password hashing.
- JWT-based stateless authentication.
- JWT-protected, owner-scoped topic create/read/update/delete operations, including optional `important` flag (`boolean`, default `false`), `204 No Content` on delete, and `@Transactional` child-note deletion on topic delete.
- JWT-protected, owner-scoped `Note` CRUD (`POST /api/topics/{topicId}/notes`, `GET /api/topics/{topicId}/notes`, `GET /api/notes/{noteId}`, `PUT /api/notes/{noteId}`, `DELETE /api/notes/{noteId}`) storing structured fields (`title`, `summary`, `keyConcepts`, `examples`, `practiceQuestions`, optional `diagram`) and `source` (`MANUAL` / `AI`).
- `POST /api/topics/{topicId}/notes/generate` (`201 Created`): verifies topic ownership before calling `NoteGenerator` / `GeminiNoteGenerator` (`RestClient`, `5s`/`20s` timeouts, `2` retries, Jakarta `Validator`), saves `NoteSource.AI` notes, and maps failures cleanly to `502`/`503`/`504` without saving partial data. The active local model is `gemini-flash-latest`; the owner has confirmed live generation works with the configured API key.
- Validation and error responses for invalid input, duplicate emails, invalid credentials, missing/non-owned topics or notes, and AI failure/rate-limit/timeout exceptions.

### Frontend

- Registration and login pages.
- Session-based JWT storage in browser `sessionStorage`.
- Private topic list with create, view, edit, delete (`204`/empty-body safe), and logout actions.
- Responsive layout plus loading, empty, validation, and API-error states.
- Local Next.js rewrite proxy to Spring Boot.
- Topic directory displays and edits the `important` flag.
- Topic detail displays saved notes, generates AI notes, shows structured note fields and raw Mermaid text, and supports editing/deleting manual or AI notes.
- Frontend API calls use the existing Next.js `/backend-api` rewrite and session-storage JWT.

## Verification evidence

Surefire test reports in `target/surefire-reports/` record 50 passing tests across 9 test classes (0 failures, 0 errors, 0 skipped):

- `GeminiNoteGeneratorTest`: 12 tests (`MockRestServiceServer`)
- `TopicServiceTest`: 11 tests
- `NoteServiceTest`: 11 tests
- `AuthServiceTest`: 5 tests
- `GlobalExceptionHandlerTest`: 5 tests
- `JwtAuthenticationFilterTest`: 3 tests
- `NoteFlowIntegrationTest`: 1 test (rolled back against local PostgreSQL, mocked `NoteGenerator`)
- `AuthFlowIntegrationTest`: 1 test (rolled back against local PostgreSQL)
- `AistudyplatformApplicationTests`: 1 test

Frontend `npm run lint` passed with zero warnings and `npm run build` passed after Slice 4. The owner subsequently confirmed live end-to-end AI generation in the browser with `gemini-flash-latest`; complete browser verification of editing, deletion, importance toggling, and failure states remains to be recorded.

## Incomplete and planned work

- Phase 1 remains formally narrowed: `subject` is a plain text field on `Topic`; an independent Subject model is deferred to a future phase if needed.
- Phase 4 Slice 4 frontend implementation is complete. Live AI generation is confirmed by the owner; the remaining Slice 4 browser scenarios still need explicit verification notes.
- No frontend automated test suite exists.
- No production CORS policy, secure HttpOnly cookie session, CSRF strategy, migration tool, Docker setup, CI pipeline, observability, or deployment configuration exists.
- No PDF, quiz, progress, RAG, agent, calendar, Moodle, caching, queue, or scaling feature is implemented.

## Next development task

Run the backend and frontend locally, then finish the live browser smoke test for topic importance, note persistence, note editing, note deletion, and AI failure states. AI generation with `gemini-flash-latest` is already confirmed. After that, review the complete Phase 4 evidence before committing.
