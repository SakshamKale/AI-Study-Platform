# Current Status

## Repository state

- Branch: `main`.
- Latest recorded commits include `0eb3b8b UI Updation`, `8e591cb Phase 4:slice 4 frontend and ui`, and `b8ca744 Phase 4:slice 4 frontend and ui`.
- The earlier Phase 4 UI/subject work is committed on `main`. Phase 5 implementation and owner verification are complete; Phase 5 code, frontend updates, and documentation are still uncommitted alongside other existing work. No commit was created as part of the Phase 5 documentation update.

## What works now

### Backend

- PostgreSQL-backed user registration and login.
- BCrypt password hashing.
- JWT-based stateless authentication.
- JWT-protected, owner-scoped topic create/read/update/delete operations, including optional `important` flag (`boolean`, default `false`), `204 No Content` on delete, `@Transactional` child-note deletion on topic delete, and `@Transactional` atomic subject rename (`PUT /api/topics/subjects/rename`) returning `404` if missing and `409` if the target subject already exists.
- JWT-protected, owner-scoped `Note` CRUD (`POST /api/topics/{topicId}/notes`, `GET /api/topics/{topicId}/notes`, `GET /api/notes/{noteId}`, `PUT /api/notes/{noteId}`, `DELETE /api/notes/{noteId}`) storing structured fields (`title`, `summary`, `keyConcepts`, `examples`, `practiceQuestions`, optional `diagram`) and `source` (`MANUAL` / `AI`).
- `POST /api/topics/{topicId}/notes/generate` (`201 Created`): verifies topic ownership before calling `NoteGenerator` / `GeminiNoteGenerator` (`RestClient`, `5s`/`30s` timeouts, `1` retry for `429`/`5xx`/connection errors, no retry on `SocketTimeoutException`, `thinkingLevel=minimal`, Jakarta `Validator`), saves `NoteSource.AI` notes, and maps failures cleanly to `502`/`503`/`504` without saving partial data. The active local model is `gemini-3.5-flash-lite`.
- Validation and error responses for invalid input, duplicate emails, invalid credentials, missing/non-owned topics or notes, subject rename conflicts/missing subjects, and AI failure/rate-limit/timeout exceptions (`502` returns `"AI request failed, please try again"`).
- Authenticated PDF upload validation at `POST /api/syllabi/upload`, including PDF signature checks, a 10 MB limit, and safe metadata responses.
- Authenticated page-aware PDF text extraction at `POST /api/syllabi/extract` using Apache PDFBox 3.0.8, with 100-page and 200,000-character limits, plus `GeminiPdfPageOcrExtractor` fallback (`PDFRenderer` 110 DPI JPEG, up to 5 pages per Gemini Vision batch, capped at `15` OCR pages) for pages with under 20 non-whitespace characters and visual content. PDFs with fewer than 5 non-whitespace characters after extraction/OCR return `422`.
- Authenticated syllabus persistence at `POST /api/syllabi` (`201 Created`) and owner-scoped retrieval at `GET /api/syllabi/{id}` (using `@EntityGraph` to load pages cleanly). The backend stores document metadata and page text in `syllabus_documents` and `syllabus_pages` inside one transaction; it does not store the original PDF binary.
- Authenticated Gemini topic suggestions at `POST /api/syllabi/{id}/suggest-topics`. The endpoint verifies syllabus ownership, closes the read query before external Gemini calls, skips blank pages, merges same-batch and cross-batch duplicates, filters invalid page references, and returns temporary suggestions. The frontend lets the user edit/select them and saves approved topics under the current subject through the existing topic API.

### Frontend

- Registration and login pages.
- Session-based JWT storage in browser `sessionStorage`.
- Subjects page (`/topics`) grouping topics by exact `subject` name with topic/important counts and temporary draft-subject entry.
- Subject detail page (`/subjects?name=...`) displaying topics for the selected subject, adding new topics without re-typing the subject, uploading a PDF syllabus with inline syllabus error/notice feedback and Gemini topic-suggestion review/approval, renaming subjects via an accessible three-dot `ActionMenu`, and editing/deleting topics via row three-dot menus.
- Responsive layout plus loading, empty, validation, and API-error states.
- Local Next.js rewrite proxy to Spring Boot.
- Topic detail displays saved notes, generates AI notes, shows structured note fields and raw Mermaid text, toggles `important`, links back to its subject page, and supports editing/deleting manual or AI notes.
- Frontend API calls use the existing Next.js `/backend-api` rewrite and session-storage JWT.

## Verification evidence

On 2026-12-22, an earlier focused Phase 5 backend verification ran offline under JDK 23 (`-o -Daether.syncContext.named.factory=noop` with ByteBuddy `-javaagent`) and passed:

```text
Tests run: 44, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

The 44 tests covered `GeminiPdfPageOcrExtractorTest` (2), `GeminiTopicSuggesterTest` (11), `SyllabusControllerTest` (6), `GlobalExceptionHandlerTest` (11), `PdfBoxTextExtractorTest` (1), `SyllabusDocumentServiceTest` (4), `SyllabusExtractionServiceTest` (6), and `SyllabusTopicSuggestionServiceTest` (3). The full Maven suite and PostgreSQL-backed integration tests (`SyllabusPersistenceFlowIntegrationTest`, `SyllabusTopicSuggestionFlowIntegrationTest`, `AuthFlowIntegrationTest`, `NoteFlowIntegrationTest`) remain to be executed outside the sandbox or against local PostgreSQL.

Frontend `npm run lint` and `npm run build` passed (`0` errors) on 2026-12-22 after adding inline syllabus errors/notices in `SubjectDetailClient.tsx` (before the final Java-only batch-size adjustment in `GeminiPdfPageOcrExtractor.java`).

Live browser testing on 2026-12-22 with the 5-page scanned `JAVA Syllabus.pdf` confirmed `GeminiPdfPageOcrExtractor` transcribed and persisted `syllabus_documents` and `syllabus_pages` to PostgreSQL. The owner subsequently confirmed that syllabus suggestions now match the intended unit/practical level, automated tests pass, and PDF topic processing completes without the previous timeout. No final test count or latency measurement was supplied for that latest verification.

Prior Maven surefire reports (`target/surefire-reports/`, prior to the latest model/thinking and Phase 5 edits) recorded **56 tests, 0 failures, 0 errors, 0 skipped**:

- `TopicServiceTest`: 14 tests (includes atomic subject rename, missing subject, and existing target conflict)
- `GeminiNoteGeneratorTest`: 13 tests in that run (updated to 14 tests in source; rerun pending)
- `NoteServiceTest`: 11 tests
- `GlobalExceptionHandlerTest`: 7 tests in that run (now 11 passing tests in the 2026-12-22 focused run)
- `AuthServiceTest`: 5 tests
- `JwtAuthenticationFilterTest`: 3 tests
- `NoteFlowIntegrationTest`: 1 test (rolled back against local PostgreSQL, mocked `NoteGenerator`)
- `AuthFlowIntegrationTest`: 1 test (rolled back against local PostgreSQL; includes atomic rename, `409` conflict, and cross-user `404` isolation)
- `AistudyplatformApplicationTests`: 1 test

Live Gemini probes earlier returned HTTP 200 for the model catalog in 289ms and structured-note output with `gemini-3.5-flash-lite` in 1,824ms, alongside occasional transient HTTP 503 responses. Manual browser testing of the Subject-grouped UI, three-dot menus, scanned/digital PDF syllabus upload + topic suggestion review, and AI notes flow remains to be recorded by the owner.

## Incomplete and planned work

- Phase 1 remains formally narrowed: `subject` is a plain text field on `Topic`; an independent Subject model is deferred to a future phase if needed.
- Subject deletion is intentionally omitted pending an explicit product decision on cascade-deleting all topics and notes under a subject.
- Phase 5 is completed and owner-verified. The owner reports that all tests pass and the PDF upload/topic suggestion flow now finishes within the request time limit. Earlier failures documented below are historical and were resolved in the latest owner verification; no new exact count or latency was provided.
- Permanent syllabus-to-subject association, RAG embeddings, and pgvector retrieval are not implemented yet.
- Manual browser verification of the Subject-grouped UI, three-dot menus (mouse, touch, keyboard, Escape), rename conflict/success, syllabus review/save, and AI notes flow remains to be recorded.
- No frontend automated test suite exists.
- No production CORS policy, secure HttpOnly cookie session, CSRF strategy, migration tool, Docker setup, CI pipeline, observability, or deployment configuration exists.
- No quiz, progress, RAG, agent, calendar, Moodle, caching, queue, or scaling feature is implemented.

## Next development task

Begin Phase 6 planning: define quiz and flashcard scope, attempt/score data, and tests before implementation. Phase 5 changes remain uncommitted and should be reviewed and committed as a separate change before or alongside the next phase, without mixing unrelated pre-existing edits.
