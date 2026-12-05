# Current Status

## Repository state

- Branch: `main`.
- Latest recorded commits include `a754907 slice 2`, `ffffdd9 Phase 4 Slice 1: add Note CRUD, Topic important flag, and docs`, and `ce191d8 Docs: finalize Phase 1 scope and fix topic delete 204 response`.
- Uncommitted working-tree changes currently hold Phase 4 Slice 3 (`POST /api/topics/{topicId}/notes/generate` in `NoteController` and `NoteService`, `diagram` schema nullability/`"null"` normalization in `GeminiNoteGenerator`, unit/integration tests, and this documentation update).

## What works now

### Backend

- PostgreSQL-backed user registration and login.
- BCrypt password hashing.
- JWT-based stateless authentication.
- JWT-protected, owner-scoped topic create/read/update/delete operations, including optional `important` flag (`boolean`, default `false`), `204 No Content` on delete, and `@Transactional` child-note deletion on topic delete.
- JWT-protected, owner-scoped `Note` CRUD (`POST /api/topics/{topicId}/notes`, `GET /api/topics/{topicId}/notes`, `GET /api/notes/{noteId}`, `PUT /api/notes/{noteId}`, `DELETE /api/notes/{noteId}`) storing structured fields (`title`, `summary`, `keyConcepts`, `examples`, `practiceQuestions`, optional `diagram`) and `source` (`MANUAL` / `AI`).
- `POST /api/topics/{topicId}/notes/generate` (`201 Created`): verifies topic ownership before calling `NoteGenerator` / `GeminiNoteGenerator` (`RestClient`, `5s`/`20s` timeouts, `2` retries, Jakarta `Validator`), saves `NoteSource.AI` notes, and maps failures cleanly to `502`/`503`/`504` without saving partial data.
- Validation and error responses for invalid input, duplicate emails, invalid credentials, missing/non-owned topics or notes, and AI failure/rate-limit/timeout exceptions.

### Frontend

- Registration and login pages.
- Session-based JWT storage in browser `sessionStorage`.
- Private topic list with create, view, edit, delete (`204`/empty-body safe), and logout actions.
- Responsive layout plus loading, empty, validation, and API-error states.
- Local Next.js rewrite proxy to Spring Boot.
- Frontend does not yet display `Topic.important`, saved `Note` records, or AI note generation (planned for Phase 4 Slice 4).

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

Frontend `npm run lint` and `npm run build` passed during Phase 3 / `api.ts` cleanup and were not rerun during Slices 1–3 because no frontend files changed. Live end-to-end generation against the real Gemini API has not been run yet (planned alongside Slice 4).

## Incomplete and planned work

- Phase 1 remains formally narrowed: `subject` is a plain text field on `Topic`; an independent Subject model is deferred to a future phase if needed.
- Phase 4 Slice 4 is planned and not yet implemented: frontend Notes/`important`/AI-generation UI and live Gemini verification.
- No frontend automated test suite exists.
- No production CORS policy, secure HttpOnly cookie session, CSRF strategy, migration tool, Docker setup, CI pipeline, observability, or deployment configuration exists.
- No PDF, quiz, progress, RAG, agent, calendar, Moodle, caching, queue, or scaling feature is implemented.

## Next development task

Plan and implement **Phase 4 Slice 4**: add frontend API types/calls (`frontend/lib/api.ts`), topic `important` toggle/display, and structured Notes + **"Generate Notes with AI"** UI in `frontend/components/TopicDetailClient.tsx`, then verify end-to-end with a live `GEMINI_API_KEY`.
