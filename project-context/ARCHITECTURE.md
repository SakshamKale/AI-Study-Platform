# Architecture

## Current system overview

```text
Browser
  |
  | http://localhost:3000
  v
Next.js frontend
  |
  | /backend-api/* rewrite during local development
  v
Spring Boot API
  |
  | Spring Data JPA / Hibernate
  v
PostgreSQL
```

The frontend and backend are separate applications. `frontend/next.config.ts` forwards `/backend-api/*` to `${BACKEND_API_ORIGIN}/api/*`. `BACKEND_API_ORIGIN` defaults to `http://localhost:8080`, which keeps the local browser same-origin and avoids a CORS policy. The same rewrite can point at a public backend HTTPS origin. There is still no explicit Spring CORS configuration.

## Backend architecture

The backend uses a layered Spring Boot design:

```text
HTTP request -> Controller -> Service -> Repository -> PostgreSQL
                               |
                               -> DTO response -> HTTP response
```

| Package | Responsibility | Main classes |
|---|---|---|
| `controller` | Defines REST routes and validates request bodies and multipart uploads | `AuthController`, `TopicController`, `NoteController`, `QuizController`, `FlashcardController`, `SyllabusController`, `StudyPlanController`, `MoodleController` |
| `service` | Authentication, authorization, topic/note/quiz/flashcard logic, PDF extraction/suggestions, RAG, owner-scoped study context, AI draft checks, planner extraction, and plan persistence | `AuthService`, `TopicService`, `NoteService`, `QuizService`, `QuizGenerationService`, `FlashcardService`, `FlashcardGenerationService`, syllabus services, `StudyContextService`, `StudyPlanDraftService`, `StudyPlanTextService`, `TimetableImageValidator`, `StudyPlanService`, `JwtService`, `JwtAuthenticationFilter`, `CustomUserDetailsService` |
| `repository` | JPA database access, including owner-scoped nearest-vector search and study plan lookups | `AppUserRepository`, `TopicRepository`, `NoteRepository`, quiz repositories, `FlashcardRepository`, `FlashcardReviewRepository`, syllabus repositories, `StudyPlanRepository` |
| `entity` | JPA table mappings | `AppUser`, `Topic`, `Note`, `NoteSource`, `Quiz`, `QuizQuestion`, `QuizAttempt`, `QuizAttemptAnswer`, `QuizSource`, `Flashcard`, `FlashcardReview`, `FlashcardReviewRating`, syllabus entities, `StudyPlan`, `StudyPlanSession` |
| `ai` | Gemini note/quiz/flashcard/topic suggestion/OCR, embedding, PDF-answer, study-plan, planner-text, and timetable-image adapters, plus shared `RestClient` timeout/retry behavior and optional Grok fallback for text generation | `AiProperties`, `XaiProperties`, `GeminiClientSupport`, note/quiz/flashcard/topic/PDF adapters, `StudyPlanGenerator`, `GeminiStudyPlanGenerator`, `PlannerInputExtractor`, `TimetableImageExtractor` |
| `dto` | API request/response and validated AI payloads for existing features and planner context/drafts/saved plans | Auth/topic/note/quiz/flashcard/syllabus DTOs, `StudyContextSnapshot`, `StudyPlanDraftRequest`, `StudyPlanDraftResponse`, `StudyPlanSaveRequest`, `StudyPlanSessionData`, `StudyPlanResponse`, generated study plan payloads |
| `config` | Spring Security and password encoder beans | `SecurityConfig`, `PasswordConfig` |
| `exception` | Application exceptions and HTTP error mapping | `GlobalExceptionHandler`, `EmailAlreadyRegisteredException`, `InvalidCredentialsException`, `TopicNotFoundException`, `SubjectNotFoundException`, `SubjectAlreadyExistsException`, `NoteNotFoundException`, `QuizNotFoundException`, `FlashcardNotFoundException`, `InvalidSyllabusFileException`, `SyllabusExtractionException`, `AiGenerationException`, `AiRateLimitException`, `AiTimeoutException` |

## Frontend architecture

| Location | Responsibility |
|---|---|
| `frontend/app/globals.css` | Shared colors, type, spacing, and sharp controls used by every screen, matching the study workspace look |
| `frontend/app/login/page.tsx` | Login form and JWT session creation |
| `frontend/app/register/page.tsx` | Registration form and success/error state |
| `frontend/app/topics/page.tsx` | Grouped Subjects directory (derived from `GET /api/topics`) and temporary draft subject launcher |
| `frontend/app/chat/page.tsx` | Temporary chat UI that searches all PDFs saved by the authenticated user and shows source file/page citations |
| `frontend/app/moodle/page.tsx` | Read-only Moodle connection, course choice, and chosen-course import; a finished import opens the study workspace |
| `frontend/app/study/page.tsx` | Study workspace with a dark left course list, center unit chat, unit PDF upload from the chat composer, confirmed delete for a chat and a subject, and a right Study context panel. Create plan, Quiz, and Flashcards sit in that right panel with the unit headings. The three-column layout styles load with this page. Unit headings are rejoined from wrapped syllabus lines before they are shown |
| `frontend/app/study-plan/page.tsx` | Route wrapper for the signed-in learner's study planning workspace |
| `frontend/components/StudyPlanClient.tsx` | Hours-per-day and exam-date form, optional timetable image or file, direct plan creation and save, plan text display, saved plan list, and delete action |
| `frontend/app/subjects/page.tsx` | Suspense boundary route for the selected Subject detail workspace |
| `frontend/components/SubjectDetailClient.tsx` | Subject header (`Rename subject` menu), add-topic form (auto-sending subject), syllabus PDF upload with inline alerts and AI topic-suggestion review, inline topic edit, and topic actions menu |
| `frontend/components/ActionMenu.tsx` | Accessible three-dot menu supporting mouse, touch, keyboard arrows, Escape, and click-outside |
| `frontend/app/topics/[id]/page.tsx` | Server route wrapper for an individual topic |
| `frontend/components/TopicDetailClient.tsx` | Client-side topic and importance controls, Notes/Quizzes/Flashcards tabs, subject back-link, and topic deletion interactions |
| `frontend/components/QuizPanel.tsx` | Manual and AI quiz creation, taking/scoring, editing before the first attempt, deletion, and attempt history |
| `frontend/components/FlashcardPanel.tsx` | Manual and AI flashcards, answer reveal, review ratings, edit/delete, and review history |
| `frontend/lib/api.ts` | Typed browser requests for authentication, topics, notes, quizzes, flashcards, syllabus workflows, PDF chat, study plans, and Moodle |
| `frontend/lib/session.ts` | `sessionStorage` token and name helpers |
| `frontend/next.config.ts` | Local API rewrite rule |

The frontend stores the login token in browser `sessionStorage`. It manually adds `Authorization: Bearer <token>` to protected topic and note requests. This is the current learning/local approach, not the final production authentication design.

## API surface

### Public authentication endpoints

| Method | Path | Request | Response | Current behaviour |
|---|---|---|---|---|
| POST | `/api/auth/register` | `name`, `email`, `password` | `id`, `name`, `email` | Returns 201. Password hash is not returned. |
| POST | `/api/auth/login` | `email`, `password` | `token`, `email`, `name` | Returns a JWT on valid credentials. |

### Authenticated topic endpoints

All topic and note endpoints require `Authorization: Bearer <JWT>`.

| Method | Path | Request | Response |
|---|---|---|---|
| POST | `/api/topics` | `subject`, `topic`, optional `important` | Topic response |
| GET | `/api/topics` | None | List of current user's topics |
| GET | `/api/topics/{id}` | None | Current user's topic |
| PUT | `/api/topics/{id}` | `subject`, `topic`, optional `important` | Updated topic |
| PUT | `/api/topics/subjects/rename` | `currentSubject`, `newSubject` | List of all updated owned topics (`404` if missing, `409` if target exists) |
| DELETE | `/api/topics/{id}` | None | 204 No Content |

Topic creation currently uses Spring's default 200 success response. Topic deletion explicitly returns 204 No Content, has no response body, and removes quiz children, flashcard reviews/cards, and notes before deleting the owned topic in the same `@Transactional` operation.

### Authenticated note endpoints

| Method | Path | Request | Response |
|---|---|---|---|
| POST | `/api/topics/{topicId}/notes` | `title`, `summary`, `keyConcepts`, `examples`, `practiceQuestions`, optional `diagram` | Created manual note (`201 Created`) |
| POST | `/api/topics/{topicId}/notes/generate` | None | AI-generated note saved with `source = AI` (`201 Created`; `502`/`503`/`504` on AI failure) |
| GET | `/api/topics/{topicId}/notes` | None | Current user's notes for that topic (`updatedAt` desc) |
| GET | `/api/notes/{noteId}` | None | Current user's note |
| PUT | `/api/notes/{noteId}` | `title`, `summary`, `keyConcepts`, `examples`, `practiceQuestions`, optional `diagram` | Updated note (preserves original `source`) |
| DELETE | `/api/notes/{noteId}` | None | 204 No Content |

Non-owned or missing topics return `TopicNotFoundException` (`404`); non-owned or missing notes return `NoteNotFoundException` (`404`).

### Authenticated quiz endpoints (Phase 6)

| Method | Path | Behavior |
|---|---|---|
| POST | `/api/topics/{topicId}/quizzes` | Create manual quiz (`201`) |
| POST | `/api/topics/{topicId}/quizzes/generate` | Generate and save an AI quiz (`201`); uses latest owned note as context when available |
| GET | `/api/topics/{topicId}/quizzes` | Owned quiz summaries with attempt count and latest score/date |
| GET | `/api/quizzes/{quizId}` | Take view with prompt/options only; no correct index or explanation |
| PUT | `/api/quizzes/{quizId}` | Replace quiz before first attempt; `409` after first attempt |
| DELETE | `/api/quizzes/{quizId}` | Remove quiz and children (`204`) |
| POST | `/api/quizzes/{quizId}/attempts` | Accept a complete answer set, score on backend, and return results |
| GET | `/api/quizzes/{quizId}/attempts` | Owner's score history, newest first |

All quiz queries are scoped by the authenticated email. A quiz contains 5–10
questions, each with four options. Attempts require exactly one in-range option
for every question. Correct answers and explanations appear after submission;
the client never supplies the score. Quiz edits lock after the first attempt.

AI quiz generation checks topic ownership, loads the newest owned note, and
calls Gemini outside an open application database transaction. `QuizService`
then starts a short transaction, rechecks the owned topic/source note, and
saves the quiz and questions together. Invalid model output or a provider
failure never reaches persistence. A nullable `quizzes.source_note_id` records
the note used; deleting that note clears the reference but preserves the quiz.

### Authenticated flashcard endpoints (Phase 6)

| Method | Path | Behavior |
|---|---|---|
| POST | `/api/topics/{topicId}/flashcards` | Create manual card (`201`) |
| POST | `/api/topics/{topicId}/flashcards/generate` | Generate and save 5–10 AI cards using the newest saved note when available; otherwise use the topic and subject (`201`) |
| GET | `/api/topics/{topicId}/flashcards` | List topic cards, newest first |
| GET | `/api/flashcards/{flashcardId}` | Read one card |
| PUT | `/api/flashcards/{flashcardId}` | Update front/back without changing review history |
| DELETE | `/api/flashcards/{flashcardId}` | Delete reviews and card (`204`) |
| POST | `/api/flashcards/{flashcardId}/reviews` | Append a rating: `AGAIN`, `HARD`, `GOOD`, or `EASY` (`201`) |
| GET | `/api/flashcards/{flashcardId}/reviews` | List review history, newest first |

Every card and review operation is scoped by the authenticated email. A review
is a new row rather than an overwrite. Card deletion removes its reviews
first. Topic deletion removes all its review rows and cards before deleting
the topic in the existing transaction.

AI flashcard generation checks topic ownership before calling Gemini. It uses
the newest owner-owned saved note as study context when available; without a
note, the topic and subject are used. Gemini output is validated before saving.
The model call runs outside a database transaction; saving the generated list
uses a short transaction and rechecks topic ownership. Generated and manual
cards share the same topic-level list and `flashcards` schema; there is no
source column distinguishing how a card was created.

The topic page presents three tabs. The Quiz tab supports manual/AI creation,
taking, backend-scored results, attempt history, editing before the first
attempt, and deletion. The Flashcards tab supports manual/AI creation, reveal,
ratings, and review history. Quiz take responses omit correct answers, so the
edit form asks the owner to choose the correct option again for each question.

## Phase 9 Moodle import

Phase 9 is a read-only Moodle integration and a natural-language planner input,
recorded as eight slices in `phases/PHASE-9.md`. Slices 1 through 8 are merged.
Slice 3 reads syllabus text already returned by `core_course_get_contents`,
extracts unit headings, and creates owner-scoped `Topic` rows under the course
subject. A `moodle_topic_links` row stores the Moodle course id and unit key so
a repeat import updates the same topic. Sections remain organization and do not
become topics. Slice 4 downloads supported PDF, DOCX, PPTX, and XLSX files from
the verified Moodle host, extracts text, stores syllabus or reference roles on
the existing document/page model, and chunks reference text. The token is sent
in the POST body, not the file URL, and is not saved or logged. Existing chat
and planner context ignore Moodle files until course-scoped unit chat. Slice 5
starts an in-process owner-scoped import job, stores progress and the
imported/skipped report without the token, and discards the in-memory token when
the job ends. Slice 6 generates a unit note from the owned unit name and
syllabus-listed topic names parsed from saved syllabus text. It does not send
full course files to Gemini. Unit chat embeds and retrieves only that course's
reference chunks, then answers with the existing citation flow. Embeddings are
not included in the answer prompt. Existing `/chat` and planner context still
ignore Moodle files. Slice 7 accepts typed free-time and exam-timetable text,
extracts exams, dates, units, and weekly windows, validates those details
against owned topics, and returns the existing unsaved draft. Slice 8 extracts
the same details from typed text or one JPEG/PNG timetable image, returns
validation issues for learner correction, and then continues through the Slice
7 unsaved draft. The image is not stored.

After Phase 9, `POST /api/moodle/courses/available` lists the courses visible to
the token without importing them. Import start requires chosen `courseIds` and
imports only those courses. After the chosen courses import, the syllabus is
read and syllabus topics are created even when the course has no teacher notes.
Topic headings can be units, modules, practical numbers, experiments, labs,
chapters, or numbered syllabus lines. If PDF text keeps several Practical No
headings on one line, each practical still becomes its own topic with a unique
key. A syllabus page can supply that text from its Moodle HTML file. Supported PDF and
Office teacher notes are imported as reference files. URL activities, default
pages, forums, PNG, `.ppt`, and other non-note content are skipped without an
on-screen error. A single file that fails to import is also omitted from the
Moodle screen. A failure that stops the whole course import is still shown.
Automatic unit-note generation runs only when the course has
at least one imported teacher note. On-demand `POST /api/moodle/units/{topicId}/notes`
remains available. `GET /api/moodle/units/{topicId}` returns that unit's listed
headings and any PDF uploaded for the unit. `POST /api/moodle/units/{topicId}/files`
saves an owned PDF as unit reference material. Unit chat uses saved syllabus
and study-note text, saved notes, and PDFs uploaded for the selected unit as
context, then Gemini generates the reply (Grok if Gemini fails). It does not
return retrieved text as the answer. When that saved text already exists, chat
does not make a new Gemini embedding call. Asking to summarize the unit
generates full notes from the existing note generator. Other questions always
generate. Defaulter lists, attendance or name lists, marks sheets, and other
non-study files are excluded from chat and note generation. Asking the unit
chat to create notes saves a note for that unit. `DELETE /api/moodle/courses/{courseId}`
deletes an owned imported subject. Download URL validation keeps the raw encoded path so names
such as `Java Practical Notes.pdf` stay downloadable. A repeated Moodle filename
in one course is imported and listed once. There is no separate file picker.

The import flow validates a public HTTPS Moodle host, verifies a
web-service token, lists available courses, and starts an owner-scoped in-process
job for the chosen courses. The token stays in memory and is discarded when the
job ends. A course becomes a subject string on `Topic`. Syllabus headings become
topics under that subject. Syllabus files and syllabus pages provide unit
context. Other supported PDF and Office files are extracted and chunked as
reference material for course-scoped chat. Embeddings stay on the existing
first-chat path. Unit notes use the unit name, syllabus topics, and study
content. Non-study files are left out of that content. Typed planner
text and one timetable image produce the existing unsaved draft, which the
learner saves explicitly. Voice input is deferred.

### Authenticated syllabus/PDF endpoints

| Method | Path | Request | Response | Current behaviour |
|---|---|---|---|---|
| POST | `/api/syllabi/upload` | `multipart/form-data`, part `file` | File metadata | Validates a PDF signature and 10 MB limit; does not store the file |
| POST | `/api/syllabi/extract` | `multipart/form-data`, part `file` | Page-aware extracted text | Validates the PDF, extracts text with PDFBox, applies Gemini Vision OCR fallback for low-text image pages, preserves page numbers, and applies page/text limits; does not store the result |

Both endpoints are protected by the existing stateless JWT security configuration. Invalid files, including filenames longer than 255 characters, return `400`; oversized requests return `413`. PDFs that require a password, exceed the page/OCR/image safety limits, cannot be read, or remain textless (under 5 non-whitespace characters even after OCR) return `422`. PDFs that open without a password are accepted even when PDFBox reports encryption.

| Method | Path | Request | Response | Current behaviour |
|---|---|---|---|---|
| POST | `/api/syllabi` | `multipart/form-data`, part `file` | Persisted document metadata and page text | Validates, extracts (with Gemini Vision OCR fallback when needed), and saves one owned document with all pages in one transaction (`201 Created`) |
| GET | `/api/syllabi/{id}` | None | Owned document metadata and page text | Loads only the authenticated user's document (with `@EntityGraph` pages); missing or non-owned documents return `404` |
| POST | `/api/syllabi/{id}/suggest-topics` | `{ "subject": "Java" }` | Temporary syllabus-level unit/practical suggestions with source page numbers | Verifies ownership, loads pages without keeping a DB transaction open during Gemini HTTP calls, skips blank pages and invalid individual suggestions, asks Gemini to choose one primary syllabus hierarchy, merges duplicates, and fails safely if no usable suggestions remain |
| POST | `/api/syllabi/chat` | `{ "question": "..." }` | Grounded answer and citations (`fileName`, `pageNumber`) | Prepares missing embeddings for all PDFs owned by the authenticated user, embeds the question, retrieves up to five nearest owned chunks with pgvector, asks Gemini to answer from that evidence, and maps only retrieved chunk IDs back to citations |
| POST | `/api/syllabi/{id}/chat` | `{ "question": "..." }` | Grounded answer and citations | The earlier single-PDF chat route remains available and applies the same owner check and citation mapping to one PDF |

### Phase 7 RAG request flow

```text
PDF upload -> owner-scoped document and page text are saved
  -> SyllabusChunkingService makes 1,000-character chunks with 150-character overlap
  -> first chat prepares missing 768-dimensional Gemini embeddings and saves them in pgvector
Question + JWT -> SyllabusChatService embeds the question
  -> SyllabusChunkRepository searches at most 5 nearest chunks for the authenticated owner
  -> GeminiSyllabusAnswerGenerator receives only those passages as untrusted evidence
  -> backend accepts citations only when their chunk IDs were actually retrieved
  -> response returns answer + PDF filename/page citations
```

The first question can take longer because missing embeddings are generated synchronously for the user's saved PDFs. Later questions can reuse persisted embeddings. Chat messages are held only in frontend memory and are not stored in PostgreSQL.

The frontend saves selected suggestions through the existing `POST /api/topics` endpoint. If Gemini fails after upload, the browser keeps the owned document ID and subject in `sessionStorage` and retries the existing suggestion endpoint without uploading again. Clearing retry state does not delete the saved document or extracted text. The subject is current frontend workflow context; it is not stored as a column on `syllabus_documents`.

## Authentication and authorization flow

```text
1. User submits email and password.
2. AuthService verifies the BCrypt password hash.
3. JwtService creates a signed JWT whose subject is the email.
4. Frontend saves the JWT in sessionStorage.
5. Frontend sends a protected request with a Bearer token.
6. JwtAuthenticationFilter validates the token and loads UserDetails.
7. Spring Security places authentication in SecurityContextHolder.
8. TopicService reads the authenticated email.
9. TopicRepository queries by both resource ownership and email.
```

`SecurityConfig` makes `/api/auth/**` public and requires authentication for all other requests. It disables CSRF and uses stateless sessions. Missing or invalid credentials on protected routes produce 401 responses.

## Database model

```text
app_users
  id                       primary key
  name                     not null
  email                    not null, unique
  password                 not null; BCrypt hash

topic
  id                       primary key
  subject                  not blank
  topic                    not blank
  important                boolean not null default false
  user_id                  not null foreign key -> app_users.id

notes
  id                       primary key
  topic_id                 not null foreign key -> topic.id
  user_id                  not null foreign key -> app_users.id
  title                    not null (max 200)
  summary                  not null (TEXT)
  key_concepts_json        not null (TEXT; JSON array)
  examples_json            not null (TEXT; JSON array)
  practice_questions_json  not null (TEXT; JSON array)
  diagram                  nullable (TEXT; optional Mermaid diagram)
  source                   not null (`MANUAL` | `AI`)
  created_at               not null timestamp
  updated_at               not null timestamp

syllabus_documents
  id                       primary key
  user_id                  not null foreign key -> app_users.id
  file_name                not null
  content_type             not null
  size_bytes               not null
  page_count               not null
  character_count          not null
  created_at               not null timestamp
  updated_at               not null timestamp

syllabus_pages
  id                       primary key
  document_id              not null foreign key -> syllabus_documents.id
  page_number              not null
  text                     not null (TEXT)

syllabus_chunks
  id                       primary key
  document_id              not null foreign key -> syllabus_documents.id
  page_number              not null
  chunk_index              not null
  text                     not null (TEXT)
  embedding                nullable pgvector vector(768)
  unique(document_id, page_number, chunk_index)

quizzes
  id                       primary key
  topic_id                 not null foreign key -> topic.id
  user_id                  not null foreign key -> app_users.id
  title                    not null (max 200)
  source                   not null (`MANUAL` | `AI`)
  source_note_id           nullable foreign key -> notes.id (AI context, if present)
  created_at               not null timestamp
  updated_at               not null timestamp

quiz_questions
  id                       primary key
  quiz_id                  not null foreign key -> quizzes.id
  position                 not null
  prompt                   not null (max 500)
  options_json             not null (four strings)
  correct_option_index     not null (0–3)
  explanation              nullable (max 1000)

quiz_attempts
  id                       primary key
  quiz_id                  not null foreign key -> quizzes.id
  user_id                  not null foreign key -> app_users.id
  correct_count            not null
  question_count           not null
  submitted_at             not null timestamp

quiz_attempt_answers
  id                       primary key
  attempt_id               not null foreign key -> quiz_attempts.id
  question_id              not null foreign key -> quiz_questions.id
  selected_option_index    not null (0–3)
  correct                  not null boolean

flashcards
  id                       primary key
  topic_id                 not null foreign key -> topic.id
  user_id                  not null foreign key -> app_users.id
  front                    not null (max 1000)
  back                     not null (max 5000)
  created_at               not null timestamp
  updated_at               not null timestamp

flashcard_reviews
  id                       primary key
  flashcard_id             not null foreign key -> flashcards.id
  user_id                  not null foreign key -> app_users.id
  rating                   not null enum string (AGAIN/HARD/GOOD/EASY)
  reviewed_at              not null timestamp

`SyllabusDocument` owns its `SyllabusPage` rows with cascade and orphan removal. It also owns `SyllabusChunk` rows; each chunk keeps its source page and an optional `vector(768)` embedding. The original PDF binary is not stored. pgvector must be installed and the `vector` extension enabled in PostgreSQL before the embedding column can be used. The nearest-chunk query filters by the authenticated user's email before returning evidence.
```

Relationships: one `AppUser` can own many `Topic`, `Note`, `Quiz`, `QuizAttempt`, `Flashcard`, `FlashcardReview`, and `SyllabusDocument` records. A syllabus document has page and chunk rows; a chunk belongs to one document and records its source page. A topic can have many notes, quizzes, and flashcards; a quiz has ordered questions and attempts; attempts have answer rows linked to quiz questions; a flashcard has review rows. Deleting a topic removes quiz answers, attempts, questions, and quizzes, flashcard reviews and cards, then notes, inside the existing topic-delete transaction. There is no chat/conversation table.

The current code has no `Subject` entity/table. Subject is stored as text on a topic. `NoteService` serializes the three list fields into `TEXT` columns using Spring Boot 4's Jackson 3 `tools.jackson.databind.ObjectMapper`. `QuizService` serializes four options per question as JSON text. `QuizGenerationService` makes owned topic/note reads, calls `QuizGenerator` without a transaction, then delegates persistence to a short transactional `QuizService` method.

## Data configuration

`application.properties` reads the database URL from `DB_URL`, then `DATABASE_URL`, and otherwise uses `jdbc:postgresql://localhost:5432/ai_study_platform`. `DatabaseUrlEnvironmentPostProcessor` converts a Render-style `postgresql://` or `postgres://` URL into a JDBC URL and adds `sslmode=require` for non-local hosts. The database username, password, and JWT signing secret are read from `DB_USERNAME`, `DB_PASSWORD`, and `JWT_SECRET`. The HTTP port is `PORT`, defaulting to `8080`. `GET /api/health` is public for host health checks. On startup the backend runs `CREATE EXTENSION IF NOT EXISTS vector`. JWT expiration is 86,400,000 milliseconds (24 hours).

It also configures `ai.gemini.*` (`gemini-3.5-flash-lite`, embedding model `gemini-embedding-2`, 768 embedding dimensions, batch size 32, `https://generativelanguage.googleapis.com`, `5000ms` connect timeout, `30000ms` read timeout, `1` max retry, `500ms` retry delay, `2048` base max output tokens with `4096` minimum for OCR/topic extraction, `thinkingLevel=minimal`) and reads the API key from `GEMINI_API_KEY` (defaulting to empty so non-AI startup/tests work without a key). Model names remain configuration-driven so they can be changed without code changes when provider availability changes. Optional Grok fallback reads `XAI_API_KEY` through `ai.xai.*` (`https://api.x.ai/v1`, model `grok-4.7`). Gemini stays the first text-generation provider. If Gemini is rate limited, times out, or is unavailable, and `XAI_API_KEY` is set, the same text request is retried with Grok. Embeddings stay on Gemini. Image requests such as OCR and timetable photos stay on Gemini.

Multipart uploads are limited to 10 MB. The 100-page limit is checked immediately after opening a PDF, before page text extraction; extracted text is limited to 200,000 characters. Pages with fewer than `20` non-whitespace characters (`syllabus.ocr.min-page-text-characters=20`) trigger `GeminiPdfPageOcrExtractor` (PDFBox `PDFRenderer` at 110 DPI JPEG, up to 5 pages per batch). More than `15` low-text pages are rejected rather than partially OCRed. Each page is capped at `12,000,000` rendered pixels via `syllabus.ocr.max-rendered-pixels`; an oversized page returns `422` before image rendering.

Hibernate schema handling is `spring.jpa.hibernate.ddl-auto=update`. No database migration tool is configured.

## Tests present

- `GeminiNoteGeneratorTest`: mocked HTTP (`MockRestServiceServer`) tests for Gemini payload parsing, `null`/blank/`"null"` diagram normalization, transient retries, timeout/rate-limit/auth failures, malformed JSON, Bean Validation errors, and blank API key handling.
- `TopicServiceTest`: owner-scoped topic CRUD service behavior, `important` flag handling, and ordered child-note cleanup on topic delete.
- `NoteServiceTest`: owner-scoped manual note CRUD, AI `generateNote` flow (ownership check before AI call, failure propagation without saving), preserving `NoteSource` on update, and missing/non-owned rejections.
- `AuthServiceTest`: registration hashing, duplicate email, valid and invalid login behavior.
- `JwtAuthenticationFilterTest`: valid, invalid, and absent Bearer token behavior.
- `GlobalExceptionHandlerTest`: `409`, `401`, `400`, `413`, `422`, `404`, `502` (`"AI request failed, please try again"`), `503`, and `504` status mappings.
- `AuthFlowIntegrationTest`: registration, login, safe response fields, and cross-user topic isolation through the Spring Security filter chain; its transaction is rolled back.
- `NoteFlowIntegrationTest`: important topic creation, AI note generation (`201`, mocked `NoteGenerator`), owner-scoped note CRUD, `400` validation, `504`/`503`/`502` AI failure handling, cross-user isolation (`404`), and topic deletion with child notes through the Spring Security filter chain; its transaction is rolled back.
- `SyllabusEmbeddingServiceTest`, `GeminiEmbeddingClientTest`, `SyllabusChatServiceTest`, and `GeminiSyllabusAnswerGeneratorTest`: embedding preparation/validation, retrieval and empty-PDF behavior, plus structured answer and citation validation.
- `SyllabusControllerTest` and `SyllabusPersistenceFlowIntegrationTest`: chat endpoint routing, multi-PDF owner isolation, and a citation from a matching PDF; Gemini adapters are mocked in integration tests.
- `QuizServiceTest`: owner-scoped manual quiz operations, safe take view, server scoring, complete/unique answer validation, edit locking after attempts, and child deletion order.
- `QuizGenerationServiceTest`: note context selection, no-note topic-only fallback, owner check before Gemini, and no persistence after provider failure.
- `GeminiQuizGeneratorTest`: Gemini structured JSON, prompt data delimiters, validation rejection, and empty API-key handling using mocked HTTP.
- `QuizFlowIntegrationTest`: authenticated manual and AI quiz operations, note-linked quiz persistence, cross-user rejection before AI, preserving a generated quiz after its source note is deleted, scoring/history, edit lock, and topic-delete cleanup against PostgreSQL; its transaction is rolled back.
- `FlashcardServiceTest`: owner checks, manual/generated save, list/update, review creation/history, and review-before-card deletion.
- `FlashcardGenerationServiceTest`: newest-note context, no-note topic/subject fallback, owner check before AI, and no persistence after provider failure.
- `GeminiFlashcardGeneratorTest`: structured Gemini payload, prompt delimiters, Bean Validation failure, and blank-key behavior using mocked HTTP.
- `FlashcardFlowIntegrationTest`: authenticated manual and generated card workflows, review history after edits, cross-user `404` isolation, provider-failure no-save behavior, card-delete cleanup, and topic-delete cleanup against PostgreSQL; its transaction is rolled back.
- `SyllabusUploadServiceTest`: valid PDF signature, empty file, invalid signature, configured file-size limit, and 255/256-character filename boundary.
- `SyllabusExtractionServiceTest`: page/text limits, 15-page OCR boundary, rejection above the OCR page limit even when a cover page has text, near-empty rejection, and extraction metadata.
- `PdfBoxTextExtractorTest`: real PDFBox extraction, early page-limit rejection, password-free encrypted PDF acceptance, and password-required PDF rejection.
- `GeminiPdfPageOcrExtractorTest`: mocked Gemini Vision transcription, `429` handling, oversized render rejection, and encrypted-PDF handling.
- `SyllabusControllerTest`: multipart upload, extraction, persistence, retrieval, topic suggestion response, and blank-subject validation contracts.
- `SyllabusDocumentServiceTest`: owner-scoped document persistence, page mapping, missing-document handling, and no-save extraction failure behavior.
- `SyllabusPersistenceFlowIntegrationTest`: authenticated persistence/retrieval and cross-user `404` isolation against PostgreSQL (present; requires the full PostgreSQL-backed Maven run).
- `GeminiTopicSuggesterTest`: structured suggestion parsing, prompt/header behavior, retries, timeout/rate-limit handling, malformed output, blank-page skipping, same-batch and cross-batch duplicate merging, invalid-item skipping, and all-invalid output rejection.
- `SyllabusTopicSuggestionServiceTest`: owner check before Gemini, page mapping, subject normalization, and AI failure propagation.
- `SyllabusTopicSuggestionFlowIntegrationTest`: real security-filter ownership check for suggestion requests with a mocked `TopicSuggester` (present; requires the PostgreSQL-backed Maven run).
- `StudyContextServiceTest`, `StudyPlanDraftServiceTest`, and `GeminiStudyPlanGeneratorTest`: owner-context mapping, empty-context handling, schedule validation, topic/date/time/availability/overlap checks, structured response parsing, and invalid model output.
- `StudyPlanServiceTest` and `StudyPlanControllerTest`: transactional save mapping, date/time/overlap validation, owner-scoped list/get/delete, and endpoint response statuses.
- `StudyPlanFlowIntegrationTest`: real JWT filter-chain flow for plan save/list/get/delete, persistence of child sessions, and cross-user `404` isolation against PostgreSQL; Gemini is not called in this integration test.
- Moodle unit tests cover connection checks, available-course listing, chosen-course import, encoded PDF download URLs, repeated filename handling, quiet skips for PNG/`.ppt` and non-note pages or URLs, syllabus-page topic creation without teacher notes, automatic unit-note skip when a course has no teacher notes or a unit already has a note, in-memory token discard, and controller responses that omit the token.

There are no frontend automated tests in the repository.

## Not implemented architecture modules

Phase 4 AI note generation is complete, including testing (owner-confirmed). Phase 5 implements PDF validation, page-aware extraction/OCR, persistence, suggestions, review, and retry. Phase 6 implements quiz/flashcard APIs, generation, scoring/review histories, and topic UI. Phase 7 RAG code is implemented and automated checks pass; live browser verification and a clean commit remain. Phase 8 study planning is implemented and automated checks pass; manual browser verification and a clean commit remain. Phase 9 slices 1 through 8 are merged. Later Moodle changes let the learner choose courses, create syllabus topics without teacher notes, and generate automatic unit notes only when teacher notes were imported; live Moodle and browser verification remain. The repository now contains Render free-deploy prep files (`Dockerfile`, `render.yaml`, `DEPLOY.md`, and `.env.example`). Those files do not deploy the app. Observability, CI, caching, scaling, and a live production deployment remain future work. Permanent syllabus-to-subject association is not implemented. Phase 10 has not started.

## Phase 8 study planner

### Study context and generation flow

The planner reads only data belonging to the authenticated user. `StudyContextService` gathers topic names and importance flags, saved syllabus page text, and quiz attempt scores. It does not currently include notes, flashcard review history, external Moodle data, or calendar events.

```text
Browser sends exam date + weekly availability + JWT
  -> POST /api/study-plans/draft
  -> StudyPlanController calls StudyPlanDraftService
  -> StudyContextService loads owner-scoped topics, syllabus pages, and quiz attempts
  -> GeminiStudyPlanGenerator receives planning data as untrusted input
  -> model returns structured session JSON
  -> backend validates topic membership, date/time bounds, availability, and overlaps
  -> browser displays an unsaved draft for user review/editing
  -> user explicitly saves -> POST /api/study-plans
  -> StudyPlanService transaction stores plan and sessions
```

The AI integration is one bounded generation request, not a tool-calling loop. Gemini cannot save a plan or trigger an external action. The server validates model output instead of relying on prompt wording.

### Study plan API

All endpoints require the existing JWT and use the email from the authenticated security context.

| Method | Path | Behavior |
|---|---|---|
| POST | `/api/study-plans/draft` | Generate an unsaved schedule from `{ examDate, weeklyAvailability }`; return `{ examDate, sessions }` |
| POST | `/api/study-plans/from-text` | Parse typed `{ freeTimeText, timetableText }`, validate extracted dates and owned units, and return the same unsaved `{ examDate, sessions }` draft |
| POST | `/api/study-plans/extract-text` | Extract typed free-time and timetable details and return exams, weekly windows, and validation issues for correction |
| POST | `/api/study-plans/extract-image` | Extract free-time text plus one JPEG/PNG timetable image or one PDF timetable file; unreadable files return `422`; the upload is not stored |
| POST | `/api/study-plans/from-details` | Revalidate corrected exams and weekly windows, then return the existing unsaved `{ examDate, sessions }` draft |
| POST | `/api/study-plans` | Persist the reviewed `{ examDate, sessions }`; return the saved plan (`201 Created`) |
| GET | `/api/study-plans` | List the current user's saved plans with sessions |
| GET | `/api/study-plans/{id}` | Read one owned plan; missing or non-owned IDs return `404` |
| DELETE | `/api/study-plans/{id}` | Delete one owned plan and its sessions (`204 No Content`) |

Draft validation rejects empty or malformed output, unknown topic names, dates outside tomorrow through the day before the exam, sessions outside a matching weekday/time window, invalid time ranges, and overlaps. Saving validates that the exam date is future, session dates precede the exam and follow today, time ranges are valid, and sessions do not overlap. There is no update endpoint yet; the browser edits the draft before saving.

### Database relationships

```text
app_users 1 ─── * study_plans
study_plans 1 ─── * study_plan_sessions
```

`StudyPlan` maps to `study_plans` and contains the owner, exam date, creation time, and an ordered session collection. `StudyPlanSession` maps to `study_plan_sessions` and contains a date, start/end time, topic label, and study goal. The parent save is transactional; cascade and orphan removal delete child sessions with their plan. The feature reuses the current PostgreSQL database and adds no external calendar/Moodle integration.

### Frontend flow and limits

The `/study-plan` page asks for hours per day and the exam date, and optionally a timetable image or file. The frontend turns hours per day into daily 09:00 windows, creates the plan through the existing draft APIs, saves it immediately, and shows the plan as text. Extract-correction and draft-review screens are not shown. Saved plans load from the backend after page refresh and can be deleted. The UI does not provide calendar export/sync, Moodle authorization, plan editing after save, user-selected syllabi, or chat history integration.

### Verification

On 2026-12-26, using JDK 23 and the configured local PostgreSQL database, the full backend suite passed 196 tests (0 failures, 0 errors, 0 skipped). The planner integration test uses real Spring Security and PostgreSQL persistence but mocks the Gemini adapter in automated tests. In `frontend/`, `npm run lint` and `npm run build` passed; the production build includes `/study-plan`. Live browser verification against Gemini and the local UI remains pending.
