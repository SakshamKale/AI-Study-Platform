# Current Status

## Repository state

- Phase 9 slices 1 through 8 and the later Moodle course-choice, syllabus, heading-search, and one-topic-per-practical changes are merged on `main`. This working tree hides per-file Moodle "could not be imported" lines after a finished import. Phase 8's manual browser verification and commit status remains as recorded below.

## What works now

- **Phase 4:** AI note generation and structured note CRUD are complete, including testing (owner-confirmed). The later full backend run also passed all 111 tests, and frontend lint/build passed.
- **Phase 5:** Syllabus upload, bounded extraction/OCR, saved page text, Gemini topic suggestions, user review, and a saved-document retry path are implemented. Automated checks pass; browser verification of retry after refresh remains pending.
- **Phase 6 Slices 1–5:** Manual and Gemini-generated quizzes/flashcards, backend quiz scoring and attempt history, rated flashcard review history, and the topic-page Notes/Quizzes/Flashcards tabs are implemented. AI quiz and flashcard generation use the newest owned saved note when available, otherwise topic/subject context. Model calls run outside database transactions; validated results are saved in short transactions. Automated backend and frontend checks pass. Manual browser verification remains pending, so Phase 6 is not marked complete.
- **Phase 7:** PDF chunking, Gemini embeddings, pgvector storage/retrieval, multi-PDF grounded chat, citation mapping, and the `/chat` UI are implemented. The full backend suite (167 tests), frontend lint, and frontend build passed on 2026-12-25. Live browser/Gemini smoke verification and a clean commit remain, so Phase 7 is not yet closed.
- **Phase 8:** Study planning is implemented end to end in the backend and local frontend. The coach reads owner-scoped topics, syllabus pages, and quiz attempt history, generates a validated schedule draft from an exam date and weekly availability, and does not save it until the user reviews and explicitly saves it. Saved plans can be listed, read, and deleted. On 2026-12-26, all 196 backend tests passed and frontend lint/build passed. Manual browser verification and a clean commit remain; Phase 8 is implemented but not yet closed under the repository completion rule.

### Backend

- PostgreSQL-backed user registration and login.
- BCrypt password hashing.
- JWT-based stateless authentication.
- JWT-protected, owner-scoped topic create/read/update/delete operations, including optional `important` flag (`boolean`, default `false`), `204 No Content` on delete, `@Transactional` cleanup of quiz, flashcard/review, and note children before topic deletion, and `@Transactional` atomic subject rename (`PUT /api/topics/subjects/rename`) returning `404` if missing and `409` if the target subject already exists.
- JWT-protected, owner-scoped `Note` CRUD (`POST /api/topics/{topicId}/notes`, `GET /api/topics/{topicId}/notes`, `GET /api/notes/{noteId}`, `PUT /api/notes/{noteId}`, `DELETE /api/notes/{noteId}`) storing structured fields (`title`, `summary`, `keyConcepts`, `examples`, `practiceQuestions`, optional `diagram`) and `source` (`MANUAL` / `AI`).
- Phase 6 quiz API supports manual and Gemini-generated quizzes. `POST /api/topics/{topicId}/quizzes/generate` uses the newest owner-scoped note when available, validates Gemini's structured payload, and saves quiz plus questions in a short transaction after the model call. It records optional `source_note_id`; deleting that note clears the link and retains the quiz.
- Phase 6 Slice 3 provides owner-scoped manual flashcard CRUD (`POST/GET /api/topics/{topicId}/flashcards`, `GET/PUT/DELETE /api/flashcards/{flashcardId}`) and append-only rated review history (`POST/GET /api/flashcards/{flashcardId}/reviews`) with `AGAIN`, `HARD`, `GOOD`, and `EASY` ratings. Editing a card retains its history; deleting a card or topic removes review rows before the card.
- Phase 6 Slice 4 adds `POST /api/topics/{topicId}/flashcards/generate`. It checks ownership, uses the newest owned note when available (otherwise subject/topic context), validates 5–10 generated cards, and saves them into the same topic-level flashcard list. Flashcards have no `source` field or schema column.
- `POST /api/topics/{topicId}/notes/generate` (`201 Created`): verifies topic ownership before calling `NoteGenerator` / `GeminiNoteGenerator` (`RestClient`, `5s`/`30s` timeouts, `1` retry for `429`/`5xx`/connection errors, no retry on `SocketTimeoutException`, `thinkingLevel=minimal`, Jakarta `Validator`), saves `NoteSource.AI` notes, and maps failures cleanly to `502`/`503`/`504` without saving partial data. The active local model is `gemini-3.5-flash-lite`.
- Validation and error responses for invalid input, duplicate emails, invalid credentials, missing/non-owned topics or notes, subject rename conflicts/missing subjects, and AI failure/rate-limit/timeout exceptions (`502` returns `"AI request failed, please try again"`).
- Authenticated PDF upload validation at `POST /api/syllabi/upload`, including PDF signature checks, a 10 MB limit, and safe metadata responses.
- Authenticated page-aware PDF text extraction at `POST /api/syllabi/extract` using Apache PDFBox 3.0.8. The 100-page limit is checked before extracting page text; extracted text is capped at 200,000 characters. Pages with under 20 non-whitespace characters use Gemini Vision OCR at 110 DPI, up to 5 pages per request. More than 15 low-text pages or a page exceeding 12 million rendered pixels returns `422` instead of silently processing a partial PDF. PDFs that open without a password are accepted even if encrypted; password-required PDFs return `422`.
- Authenticated syllabus persistence at `POST /api/syllabi` (`201 Created`) and owner-scoped retrieval at `GET /api/syllabi/{id}` (using `@EntityGraph` to load pages cleanly). The backend stores document metadata and page text in `syllabus_documents` and `syllabus_pages` inside one transaction; it does not store the original PDF binary.
- Authenticated Gemini topic suggestions at `POST /api/syllabi/{id}/suggest-topics`. The endpoint verifies syllabus ownership, closes the read query before external Gemini calls, skips blank pages and invalid individual model suggestions, merges duplicates, and fails if no usable suggestions remain. The frontend lets the user review and approve topics. If Gemini fails after upload, the document ID and subject stay in `sessionStorage` so the user can retry after refresh without re-uploading. Clearing retry state does not delete stored extracted text.
- Phase 7 RAG persistence: `SyllabusDocumentService` saves page text and creates `SyllabusChunk` rows (1,000 characters per chunk with 150-character overlap). `SyllabusChunk.embedding` is a nullable `vector(768)` column. `GeminiEmbeddingClient` uses configured `gemini-embedding-2` embeddings in batches of 32. On the first chat, `SyllabusEmbeddingService` prepares missing embeddings for the user's saved PDFs; later requests reuse them.
- Phase 7 RAG endpoints: `POST /api/syllabi/chat` searches across all PDFs owned by the authenticated user; `POST /api/syllabi/{id}/chat` remains available for one owned PDF. `SyllabusChatService` retrieves up to five nearest chunks through an email-scoped repository query, calls `GeminiSyllabusAnswerGenerator` with retrieved evidence, and maps only retrieved chunk IDs to PDF filename/page citations. Chat history is not persisted.
- Phase 8 study plan endpoints: `POST /api/study-plans/draft` returns a validated, unsaved Gemini draft from the requested exam date and weekly availability, plus owner-scoped topics, extracted syllabus pages, and quiz attempt summaries. `POST /api/study-plans` saves a user-reviewed plan and its sessions. `GET /api/study-plans`, `GET /api/study-plans/{id}`, and `DELETE /api/study-plans/{id}` operate only on plans owned by the authenticated account. Session dates/times, availability boundaries, allowed topic references, and overlap are checked before returning an AI draft; saved session ranges and overlaps are checked by the service.
- Phase 9 slice 7 adds `POST /api/study-plans/from-text`. It accepts typed free-time text and typed exam-timetable text, asks Gemini to extract exams, dates, units, and weekly windows, then validates future exam dates and matches each unit to one owned topic before calling the existing unsaved draft planner. The response is the existing `{ examDate, sessions }` draft. The plan is not saved until the existing Save action.
- Phase 9 slice 8 adds `POST /api/study-plans/extract-text`, `POST /api/study-plans/extract-image`, and `POST /api/study-plans/from-details`. Extraction returns exams, weekly windows, and validation issues so the learner can correct missing or incorrect details. One JPEG or PNG timetable image is accepted, checked for type, a 10 MB size limit, and a 12,000,000-pixel bound, and is not stored. Unreadable images return `422`. Corrected details are revalidated and then continue through the Slice 7 unsaved draft planner.
- Phase 8 persistence: `study_plans` belongs to an `app_users` row; `study_plan_sessions` belongs to one plan. Saving the parent and its sessions is transactional, and deleting a plan removes its sessions through JPA cascade/orphan removal. The AI draft is never persisted automatically.
- Phase 9 Moodle endpoints: `POST /api/moodle/connection-check`, `POST /api/moodle/courses/available`, `POST /api/moodle/imports`, `GET /api/moodle/imports/{id}`, `POST /api/moodle/courses/import`, `GET /api/moodle/courses`, `POST /api/moodle/units/{topicId}/notes`, and `POST /api/moodle/units/{topicId}/chat`. Course listing returns the token-visible courses without importing them. Import start requires at least one chosen `courseIds` value and imports only those courses. After a chosen course is imported, the syllabus is read and syllabus topics are created even when the course has no teacher notes. Topic headings can be units, modules, practical numbers, experiments, labs, chapters, or numbered syllabus lines. When PDF text keeps several Practical No headings on one line, each practical still becomes its own topic. A Part B or repeated practical number gets a separate key. A syllabus page can supply that text from its Moodle HTML file. Supported PDF and Office teacher notes are imported as reference files. URL activities, default pages, forums, PNG, `.ppt`, and other non-note content are skipped without an on-screen error. A single file that fails to import is also left off the Moodle screen. A failure that stops the whole course import is still shown. Automatic unit-note generation runs only when the course has at least one imported teacher note. On-demand note generation remains available. The token is held in memory only for the running job and is not saved or logged. Moodle file download URLs keep encoded filename characters such as `%20`. Repeated Moodle file listings are stored and shown once per filename in a course. A unit note is generated from the unit name and syllabus-listed topic names. Unit chat retrieves reference chunks from that Moodle course only.

### Frontend

- Registration and login pages.
- Session-based JWT storage in browser `sessionStorage`.
- Subjects page (`/topics`) grouping topics by exact `subject` name with topic/important counts and temporary draft-subject entry.
- Subject detail page (`/subjects?name=...`) displaying topics for the selected subject, adding new topics without re-typing the subject, uploading a PDF syllabus with inline status, retry-after-refresh for Gemini failures, suggestion review/approval, clear feedback when all selected topics already exist, subject renaming, and topic edit/delete menus.
- Responsive layout plus loading, empty, validation, and API-error states.
- Local Next.js rewrite proxy to Spring Boot.
- `/chat` offers temporary chat across all saved user PDFs. Responses show cited filenames and pages; leaving or refreshing clears the conversation.
- `/study-plan` collects the exam date and weekly study windows, or typed free-time plus a typed exam timetable or one JPEG/PNG timetable image. Extracted exams and study windows are shown for correction before the backend creates an unsaved draft. The user can edit session dates, times, topic names, and goals or remove sessions, and saves only after the explicit “Save reviewed plan” action. It lists saved plans and supports deleting them. This page does not connect to a calendar.
- `/moodle` checks a public HTTPS Moodle site, lists the available courses, and lets the learner choose which courses to import. There is no separate file picker. After the chosen courses import, the page reloads imported courses, syllabus topics, and any automatically generated unit notes. Courses with a syllabus and no teacher notes still show their syllabus topics. Non-note Moodle pages, submission URLs, and per-file "could not be imported" lines are not shown as import errors. The finished import status remains visible. Each unit can still generate a note on demand and ask a course-scoped question. The token field is cleared when the job starts and is not stored.
- Topic detail displays saved notes, generates AI notes, shows structured note fields and raw Mermaid text, toggles `important`, links back to its subject page, and supports editing/deleting manual or AI notes.
- The topic detail page now has Notes, Quizzes, and Flashcards tabs. The Quiz tab supports manual/AI creation, taking, backend-scored results, attempt history, edit before first attempt, and deletion. The Flashcards tab supports manual/AI creation, answer reveal, review ratings, edit/delete, and review history. Quiz edits require selecting correct answers again because take responses intentionally omit the answer key.
- Frontend API calls use the existing Next.js `/backend-api` rewrite and session-storage JWT.

## Verification evidence

On 2026-12-23, the full backend suite passed under JDK 23 with the local PostgreSQL database available:

```text
Tests run: 111, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

The focused Phase 5 suite also passed 35 tests with no failures or errors. It includes the OCR limit boundary, password-free and password-required PDFs, OCR render-size rejection, invalid suggestion filtering, and filename length limits.

On 2026-12-23, frontend `npm run lint` and `npm run build` both passed. No frontend automated test suite exists. Live browser verification of retrying topic suggestions after a refresh has not yet been performed.

After Phase 6 Slice 1, the targeted Maven run passed 36 tests and the full backend suite passed 123 tests. After Slice 2, the focused run passed 29 tests and the full backend suite passed 132 tests. After Slice 3, the focused command passed 37 tests and the full backend suite passed 141 tests. After Slice 4, a focused command passed 45 tests and the full backend suite passed **149 tests**, each with 0 failures, 0 errors, and 0 skipped, using JDK 23 and local PostgreSQL. After Slice 5, frontend `npm run lint` and `npm run build` passed on 2026-12-24. There is no automated frontend test suite, and manual browser verification has not been recorded.

On 2026-12-25, the Phase 7 full backend suite passed **167 tests**, 0 failures, 0 errors, and 0 skipped, using JDK 23 and local PostgreSQL. Frontend `npm run lint` and `npm run build` passed. The integration tests use mocked Gemini adapters; a live browser/Gemini smoke test across the owner's saved PDFs has not been recorded. `git diff --check` passed; Git printed only line-ending conversion warnings.

On 2026-12-26, the full backend suite passed **196 tests**, 0 failures, 0 errors, and 0 skipped, using JDK 23 and local PostgreSQL. This includes authenticated study plan persistence, list/read/delete, and cross-user isolation tests; Gemini is mocked in automated tests. In `frontend/`, `npm run lint` and `npm run build` both passed, and the production build included `/study-plan`. The page has not yet been manually exercised in a browser with a live Gemini request.

On 2026-12-28, the Phase 9 slice 6 backend suite passed **251 tests**, 0 failures, 0 errors, and 0 skipped, using JDK 23 and local PostgreSQL. Gemini and Moodle are mocked. Frontend `npm run lint` and `npm run build` passed. A live Moodle browser check, a live Gemini unit-note or unit-chat check, and a PostgreSQL two-user isolation check for unit study remain unrecorded.

On 2026-12-28, the Phase 9 slice 7 backend suite passed **258 tests**, 0 failures, 0 errors, and 0 skipped, using JDK 23 and local PostgreSQL. Gemini is mocked. Frontend `npm run lint` and `npm run build` passed. A live Gemini typed-planner check and a browser check of the `/study-plan` text form remain unrecorded.

On 2026-12-28, the Phase 9 slice 8 backend suite passed **271 tests**, 0 failures, 0 errors, and 0 skipped, using JDK 23 and local PostgreSQL. Gemini is mocked. Frontend `npm run lint` and `npm run build` passed. A live Gemini image or typed-planner check, a browser check of extracted-detail correction, and a PostgreSQL two-user isolation check for planner extraction remain unrecorded.

On 2026-12-28, the post-Phase-9 Moodle course-choice change passed **281 tests**, 0 failures, 0 errors, and 0 skipped, using JDK 23 and local PostgreSQL. Gemini and Moodle are mocked. Frontend `npm run lint` and `npm run build` passed. A live Moodle import of chosen courses, a live import of a PDF whose name contains spaces, a browser check of course choice and automatic unit notes, and a live Gemini unit-note check remain unrecorded.

On 2026-12-28, the Moodle syllabus-without-notes change passed **284 tests**, 0 failures, 0 errors, and 0 skipped, using JDK 23 and local PostgreSQL. Gemini and Moodle are mocked. Frontend `npm run lint` and `npm run build` passed. A live Moodle import of a practical course with a syllabus and no teacher notes, a browser check that non-note pages do not appear as errors, and a live Gemini unit-note check remain unrecorded.

On 2026-12-28, the broader Moodle syllabus heading search passed **290 tests**, 0 failures, 0 errors, and 0 skipped, using JDK 23 and local PostgreSQL. Gemini and Moodle are mocked. Frontend `npm run lint` and `npm run build` passed. A live Moodle import of a practical syllabus that uses Practical No headings remains unrecorded.

On 2026-12-28, the one-topic-per-practical split passed **293 tests**, 0 failures, 0 errors, and 0 skipped, using JDK 23 and local PostgreSQL. Gemini and Moodle are mocked. Frontend `npm run lint` and `npm run build` passed. The saved OOP Java syllabus text extracts 12 practical topics in a local check. A live re-import of that course after this change remains unrecorded.

On 2026-12-28, hiding per-file Moodle import errors passed **294 tests**, 0 failures, 0 errors, and 0 skipped, using JDK 23 and local PostgreSQL. Gemini and Moodle are mocked. Frontend `npm run lint` and `npm run build` passed. A live Moodle re-import that confirms the red per-file list is gone remains unrecorded.

## Incomplete and planned work

- Phase 1 remains formally narrowed: `subject` is a plain text field on `Topic`; an independent Subject model is deferred to a future phase if needed.
- Subject deletion is intentionally omitted pending an explicit product decision on cascade-deleting all topics and notes under a subject.
- Phase 5 retry-after-refresh browser verification and Phase 6 quiz/flashcard browser verification remain pending, along with clean commits for those phases.
- Phase 7 is implemented and automated checks pass, but it is not closed until the live browser/Gemini smoke test and clean commit are completed.
- Phase 8 implementation and automated verification are complete, but the phase is not closed until the owner reviews it in a browser and a clean commit exists. It does not create external calendar events or connect Moodle.
- Permanent syllabus-to-subject association is not implemented. It is not required for Phase 7 because chat searches all saved PDFs owned by the authenticated user.
- Manual browser verification of the new retry-after-refresh flow remains to be recorded.
- No frontend automated test suite exists.
- No production CORS policy, secure HttpOnly cookie session, CSRF strategy, migration tool, Docker setup, CI pipeline, observability, or deployment configuration exists.
- Calendar event creation, progress dashboard, caching, queue, and scaling features are not implemented.

## Phase 9 plan

Phase 9 slices 1 through 8 are merged. Slice 8 extracts typed or image timetable details, lets the learner correct them, and continues through the existing unsaved planner draft. Backend validation remains authoritative for exam dates and owned unit matches. The draft is not saved until the existing Save action. Voice input remains deferred. The Moodle token is not saved or logged.

After Phase 9, the learner chooses which Moodle courses to import. Later merged changes import the course syllabus even when the course has no teacher notes, read Practical No headings as topics, and create one topic per practical when those headings share one line. This working tree hides per-file Moodle import failures on the finished import screen. Phase 10 has not started.

## Next development task

Next, review the hidden per-file Moodle errors: re-import the OOP Java course, confirm the finished status stays visible, confirm the red per-file "could not be imported" list is gone, and confirm practical topics still appear. Separate earlier review work remains for Phase 5, Phase 6, Phase 7, Phase 8, and Phase 9 live checks. Do not start Phase 10 until this change is reviewed.
