# Current Status

## Repository state

- Branch: `main`.
- Latest recorded commits include `b8ca744 Phase 4:slice 4 frontend and ui`, `9b8aa3b slice 4`, and `11eab01 Phase 4 Slice 3: wire AI note generation endpoint and update docs`.
- Working tree changes add the Subject-grouped study workflow: atomic backend subject rename (`PUT /api/topics/subjects/rename`), grouped Subjects page (`/topics`), Subject detail page (`/subjects?name=...`), accessible three-dot `ActionMenu`, updated `TopicDetailClient` subject navigation, tests, and documentation updates (`phases/` left untouched).

## What works now

### Backend

- PostgreSQL-backed user registration and login.
- BCrypt password hashing.
- JWT-based stateless authentication.
- JWT-protected, owner-scoped topic create/read/update/delete operations, including optional `important` flag (`boolean`, default `false`), `204 No Content` on delete, `@Transactional` child-note deletion on topic delete, and `@Transactional` atomic subject rename (`PUT /api/topics/subjects/rename`) returning `404` if missing and `409` if the target subject already exists.
- JWT-protected, owner-scoped `Note` CRUD (`POST /api/topics/{topicId}/notes`, `GET /api/topics/{topicId}/notes`, `GET /api/notes/{noteId}`, `PUT /api/notes/{noteId}`, `DELETE /api/notes/{noteId}`) storing structured fields (`title`, `summary`, `keyConcepts`, `examples`, `practiceQuestions`, optional `diagram`) and `source` (`MANUAL` / `AI`).
- `POST /api/topics/{topicId}/notes/generate` (`201 Created`): verifies topic ownership before calling `NoteGenerator` / `GeminiNoteGenerator` (`RestClient`, `5s`/`12s` timeouts, `1` retry, `thinkingBudget=0`, Jakarta `Validator`), saves `NoteSource.AI` notes, and maps failures cleanly to `502`/`503`/`504` without saving partial data (including retrying `RestClientException` timeout causes). The active local model is `gemini-flash-latest`.
- Validation and error responses for invalid input, duplicate emails, invalid credentials, missing/non-owned topics or notes, subject rename conflicts/missing subjects, and AI failure/rate-limit/timeout exceptions.

### Frontend

- Registration and login pages.
- Session-based JWT storage in browser `sessionStorage`.
- Subjects page (`/topics`) grouping topics by exact `subject` name with topic/important counts and temporary draft-subject entry.
- Subject detail page (`/subjects?name=...`) displaying topics for the selected subject, adding new topics without re-typing the subject, renaming subjects via an accessible three-dot `ActionMenu`, and editing/deleting topics via row three-dot menus.
- Responsive layout plus loading, empty, validation, and API-error states.
- Local Next.js rewrite proxy to Spring Boot.
- Topic detail displays saved notes, generates AI notes, shows structured note fields and raw Mermaid text, toggles `important`, links back to its subject page, and supports editing/deleting manual or AI notes.
- Frontend API calls use the existing Next.js `/backend-api` rewrite and session-storage JWT.

## Verification evidence

Maven suite (`.\mvnw.cmd test`) passed with **56 tests, 0 failures, 0 errors, 0 skipped**:

- `TopicServiceTest`: 14 tests (includes atomic subject rename, missing subject, and existing target conflict)
- `GeminiNoteGeneratorTest`: 13 tests (`MockRestServiceServer` + `RestClientException` timeout retry check + `thinkingBudget` check)
- `NoteServiceTest`: 11 tests
- `GlobalExceptionHandlerTest`: 7 tests (includes `404` `SubjectNotFoundException` and `409` `SubjectAlreadyExistsException`)
- `AuthServiceTest`: 5 tests
- `JwtAuthenticationFilterTest`: 3 tests
- `NoteFlowIntegrationTest`: 1 test (rolled back against local PostgreSQL, mocked `NoteGenerator`)
- `AuthFlowIntegrationTest`: 1 test (rolled back against local PostgreSQL; includes atomic rename, `409` conflict, and cross-user `404` isolation)
- `AistudyplatformApplicationTests`: 1 test

Frontend `npm run lint` and `npm run build` passed cleanly after the Subject-grouped UI changes (`0` errors). Manual browser testing of the new grouped Subjects / Subject detail / three-dot menu / AI note flow remains to be completed by the owner.

## Incomplete and planned work

- Phase 1 remains formally narrowed: `subject` is a plain text field on `Topic`; an independent Subject model is deferred to a future phase if needed.
- Subject deletion is intentionally omitted pending an explicit product decision on cascade-deleting all topics and notes under a subject.
- Manual browser verification of the Subject-grouped UI, three-dot menus (mouse, touch, keyboard, Escape), rename conflict/success, and AI notes flow remains to be recorded.
- No frontend automated test suite exists.
- No production CORS policy, secure HttpOnly cookie session, CSRF strategy, migration tool, Docker setup, CI pipeline, observability, or deployment configuration exists.
- No PDF, quiz, progress, RAG, agent, calendar, Moodle, caching, queue, or scaling feature is implemented.

## Next development task

Run the backend and frontend locally, complete the manual browser test checklist for the Subject-grouped UI and AI notes flow, and commit the changes cleanly before starting Phase 5.
