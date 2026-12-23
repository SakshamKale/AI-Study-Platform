# Current Status

## Repository state

- Branch: `main`.
- Phase 5 was committed on `main` as `b8106e6 Phase 5 complete`.
- The current Phase 5 reliability fixes are uncommitted working-tree changes based on that commit. No unrelated pre-existing work was present when this task started.

## What works now

- **Phase 4:** AI note generation and structured note CRUD are complete, including testing (owner-confirmed). The later full backend run also passed all 111 tests, and frontend lint/build passed.
- **Phase 5:** Syllabus upload, bounded extraction/OCR, saved page text, Gemini topic suggestions, user review, and a saved-document retry path are implemented. Automated checks pass; browser verification of retry after refresh remains pending.
- **Phase 6 Slices 1–3:** Manual quizzes, backend scoring/attempt history, validated Gemini quiz generation, and manual topic-level flashcards with rated review history are implemented. AI quiz generation uses the newest owned saved note when available, otherwise topic/subject context. AI calls run outside database transactions; validated results are persisted in short transactions. AI flashcard generation and quiz/flashcard UI are not implemented yet.

### Backend

- PostgreSQL-backed user registration and login.
- BCrypt password hashing.
- JWT-based stateless authentication.
- JWT-protected, owner-scoped topic create/read/update/delete operations, including optional `important` flag (`boolean`, default `false`), `204 No Content` on delete, `@Transactional` cleanup of quiz, flashcard/review, and note children before topic deletion, and `@Transactional` atomic subject rename (`PUT /api/topics/subjects/rename`) returning `404` if missing and `409` if the target subject already exists.
- JWT-protected, owner-scoped `Note` CRUD (`POST /api/topics/{topicId}/notes`, `GET /api/topics/{topicId}/notes`, `GET /api/notes/{noteId}`, `PUT /api/notes/{noteId}`, `DELETE /api/notes/{noteId}`) storing structured fields (`title`, `summary`, `keyConcepts`, `examples`, `practiceQuestions`, optional `diagram`) and `source` (`MANUAL` / `AI`).
- Phase 6 quiz API supports manual and Gemini-generated quizzes. `POST /api/topics/{topicId}/quizzes/generate` uses the newest owner-scoped note when available, validates Gemini's structured payload, and saves quiz plus questions in a short transaction after the model call. It records optional `source_note_id`; deleting that note clears the link and retains the quiz.
- Phase 6 Slice 3 provides owner-scoped manual flashcard CRUD (`POST/GET /api/topics/{topicId}/flashcards`, `GET/PUT/DELETE /api/flashcards/{flashcardId}`) and append-only rated review history (`POST/GET /api/flashcards/{flashcardId}/reviews`) with `AGAIN`, `HARD`, `GOOD`, and `EASY` ratings. Editing a card retains its history; deleting a card or topic removes review rows before the card.
- `POST /api/topics/{topicId}/notes/generate` (`201 Created`): verifies topic ownership before calling `NoteGenerator` / `GeminiNoteGenerator` (`RestClient`, `5s`/`30s` timeouts, `1` retry for `429`/`5xx`/connection errors, no retry on `SocketTimeoutException`, `thinkingLevel=minimal`, Jakarta `Validator`), saves `NoteSource.AI` notes, and maps failures cleanly to `502`/`503`/`504` without saving partial data. The active local model is `gemini-3.5-flash-lite`.
- Validation and error responses for invalid input, duplicate emails, invalid credentials, missing/non-owned topics or notes, subject rename conflicts/missing subjects, and AI failure/rate-limit/timeout exceptions (`502` returns `"AI request failed, please try again"`).
- Authenticated PDF upload validation at `POST /api/syllabi/upload`, including PDF signature checks, a 10 MB limit, and safe metadata responses.
- Authenticated page-aware PDF text extraction at `POST /api/syllabi/extract` using Apache PDFBox 3.0.8. The 100-page limit is checked before extracting page text; extracted text is capped at 200,000 characters. Pages with under 20 non-whitespace characters use Gemini Vision OCR at 110 DPI, up to 5 pages per request. More than 15 low-text pages or a page exceeding 12 million rendered pixels returns `422` instead of silently processing a partial PDF. PDFs that open without a password are accepted even if encrypted; password-required PDFs return `422`.
- Authenticated syllabus persistence at `POST /api/syllabi` (`201 Created`) and owner-scoped retrieval at `GET /api/syllabi/{id}` (using `@EntityGraph` to load pages cleanly). The backend stores document metadata and page text in `syllabus_documents` and `syllabus_pages` inside one transaction; it does not store the original PDF binary.
- Authenticated Gemini topic suggestions at `POST /api/syllabi/{id}/suggest-topics`. The endpoint verifies syllabus ownership, closes the read query before external Gemini calls, skips blank pages and invalid individual model suggestions, merges duplicates, and fails if no usable suggestions remain. The frontend lets the user review and approve topics. If Gemini fails after upload, the document ID and subject stay in `sessionStorage` so the user can retry after refresh without re-uploading. Clearing retry state does not delete stored extracted text.

### Frontend

- Registration and login pages.
- Session-based JWT storage in browser `sessionStorage`.
- Subjects page (`/topics`) grouping topics by exact `subject` name with topic/important counts and temporary draft-subject entry.
- Subject detail page (`/subjects?name=...`) displaying topics for the selected subject, adding new topics without re-typing the subject, uploading a PDF syllabus with inline status, retry-after-refresh for Gemini failures, suggestion review/approval, clear feedback when all selected topics already exist, subject renaming, and topic edit/delete menus.
- Responsive layout plus loading, empty, validation, and API-error states.
- Local Next.js rewrite proxy to Spring Boot.
- Topic detail displays saved notes, generates AI notes, shows structured note fields and raw Mermaid text, toggles `important`, links back to its subject page, and supports editing/deleting manual or AI notes.
- Quiz APIs support manual and AI-generated owner-scoped quizzes and attempts. Flashcard APIs support manual cards and review history. There is no quiz or flashcard UI yet.
- Frontend API calls use the existing Next.js `/backend-api` rewrite and session-storage JWT.

## Verification evidence

On 2026-12-23, the full backend suite passed under JDK 23 with the local PostgreSQL database available:

```text
Tests run: 111, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

The focused Phase 5 suite also passed 35 tests with no failures or errors. It includes the OCR limit boundary, password-free and password-required PDFs, OCR render-size rejection, invalid suggestion filtering, and filename length limits.

On 2026-12-23, frontend `npm run lint` and `npm run build` both passed. No frontend automated test suite exists. Live browser verification of retrying topic suggestions after a refresh has not yet been performed.

After Phase 6 Slice 1, the targeted Maven run passed 36 tests and the full backend suite passed 123 tests. After Slice 2, the focused run passed 29 tests and the full backend suite passed 132 tests. After Slice 3, the focused command passed **37 tests** and the full backend suite passed **141 tests**, each with 0 failures, 0 errors, and 0 skipped, using JDK 23 and local PostgreSQL.

## Incomplete and planned work

- Phase 1 remains formally narrowed: `subject` is a plain text field on `Topic`; an independent Subject model is deferred to a future phase if needed.
- Subject deletion is intentionally omitted pending an explicit product decision on cascade-deleting all topics and notes under a subject.
- Phase 5 is committed as `b8106e6`; the reliability fixes described above are currently implemented and tested but not yet committed.
- Permanent syllabus-to-subject association, RAG embeddings, and pgvector retrieval are not implemented yet.
- Manual browser verification of the new retry-after-refresh flow remains to be recorded.
- No frontend automated test suite exists.
- No production CORS policy, secure HttpOnly cookie session, CSRF strategy, migration tool, Docker setup, CI pipeline, observability, or deployment configuration exists.
- AI flashcard generation, quiz/flashcard UI, progress dashboard, RAG, agent, calendar, Moodle, caching, queue, and scaling features are not implemented.

## Next development task

Next, proceed to Phase 6 Slice 4 planning and implementation: generate validated flashcards from saved study content, with model calls outside database transactions. Then build quiz/flashcard UI in Slice 5. Phase 5 reliability work and Phase 6 changes are in the uncommitted working tree; keep them intact.
