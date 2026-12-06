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

The frontend and backend are separate local applications. `frontend/next.config.ts` forwards `/backend-api/*` to `http://localhost:8080/api/*`. This avoids a local browser CORS issue. There is no explicit Spring CORS configuration for separately deployed frontend and backend origins.

## Backend architecture

The backend uses a layered Spring Boot design:

```text
HTTP request -> Controller -> Service -> Repository -> PostgreSQL
                               |
                               -> DTO response -> HTTP response
```

| Package | Responsibility | Main classes |
|---|---|---|
| `controller` | Defines REST routes and validates request bodies | `AuthController`, `TopicController`, `NoteController` |
| `service` | Authentication, authorization, topic and note business logic, JWT processing, Jackson 3 list serialization | `AuthService`, `TopicService`, `NoteService`, `JwtService`, `JwtAuthenticationFilter`, `CustomUserDetailsService` |
| `repository` | JPA database access | `AppUserRepository`, `TopicRepository`, `NoteRepository` |
| `entity` | JPA table mappings | `AppUser`, `Topic`, `Note`, `NoteSource` |
| `ai` | AI provider configuration, interface, and Gemini `RestClient` integration (timeouts, retries, structured output validation) | `AiProperties`, `NoteGenerator`, `GeminiNoteGenerator` |
| `dto` | API request, response, and AI payload validation shapes | `RegisterRequest`, `LoginRequest`, `AuthResponse`, `UserResponse`, `TopicRequest`, `TopicResponse`, `RenameSubjectRequest`, `NoteRequest`, `NoteResponse`, `GeneratedNotePayload`, `NoteValidationConstants` |
| `config` | Spring Security and password encoder beans | `SecurityConfig`, `PasswordConfig` |
| `exception` | Application exceptions and HTTP error mapping | `GlobalExceptionHandler`, `EmailAlreadyRegisteredException`, `InvalidCredentialsException`, `TopicNotFoundException`, `SubjectNotFoundException`, `SubjectAlreadyExistsException`, `NoteNotFoundException`, `AiGenerationException`, `AiRateLimitException`, `AiTimeoutException` |

## Frontend architecture

| Location | Responsibility |
|---|---|
| `frontend/app/login/page.tsx` | Login form and JWT session creation |
| `frontend/app/register/page.tsx` | Registration form and success/error state |
| `frontend/app/topics/page.tsx` | Grouped Subjects directory (derived from `GET /api/topics`) and temporary draft subject launcher |
| `frontend/app/subjects/page.tsx` | Suspense boundary route for the selected Subject detail workspace |
| `frontend/components/SubjectDetailClient.tsx` | Subject header (`Rename subject` menu), add-topic form (auto-sending subject), inline topic edit, and topic actions menu |
| `frontend/components/ActionMenu.tsx` | Accessible three-dot menu supporting mouse, touch, keyboard arrows, Escape, and click-outside |
| `frontend/app/topics/[id]/page.tsx` | Server route wrapper for an individual topic |
| `frontend/components/TopicDetailClient.tsx` | Client-side topic, importance, AI generation, note display/edit/delete, subject back-link, and topic deletion interactions |
| `frontend/lib/api.ts` | Typed browser requests for authentication, topics, and notes |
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

Topic creation currently uses Spring's default 200 success response. Topic deletion explicitly returns 204 No Content, has no response body, and deletes owned child notes in the same `@Transactional` operation.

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
```

Relationships: one `AppUser` can own many `Topic` and `Note` records, and one `Topic` can have many `Note` records. Each `Topic` has a lazy `@ManyToOne` reference to one owner, and each `Note` has lazy `@ManyToOne` references to its `Topic` and owner `AppUser`. Deleting a `Topic` deletes its owned `Note` rows first inside a transaction.

The current code has no `Subject` entity/table. Subject is stored as text on a topic. `NoteService` serializes the three list fields into `TEXT` columns using Spring Boot 4's Jackson 3 `tools.jackson.databind.ObjectMapper`.

## Data configuration

`application.properties` configures PostgreSQL at `jdbc:postgresql://localhost:5432/ai_study_platform`. The database username, password, and JWT signing secret are read from `DB_USERNAME`, `DB_PASSWORD`, and `JWT_SECRET` environment variables. JWT expiration is 86,400,000 milliseconds (24 hours).

It also configures `ai.gemini.*` (`gemini-flash-latest`, `https://generativelanguage.googleapis.com`, `5000ms` connect timeout, `12000ms` read timeout, `1` max retry, `500ms` retry delay, `2048` max output tokens, `thinkingBudget=0`) and reads the API key from `GEMINI_API_KEY` (defaulting to empty so non-AI startup/tests work without a key). The model name remains configuration-driven so it can be changed without code changes when provider availability changes.

Hibernate schema handling is `spring.jpa.hibernate.ddl-auto=update`. No database migration tool is configured.

## Tests present

- `GeminiNoteGeneratorTest`: mocked HTTP (`MockRestServiceServer`) tests for Gemini payload parsing, `null`/blank/`"null"` diagram normalization, transient retries, timeout/rate-limit/auth failures, malformed JSON, Bean Validation errors, and blank API key handling.
- `TopicServiceTest`: owner-scoped topic CRUD service behavior, `important` flag handling, and ordered child-note cleanup on topic delete.
- `NoteServiceTest`: owner-scoped manual note CRUD, AI `generateNote` flow (ownership check before AI call, failure propagation without saving), preserving `NoteSource` on update, and missing/non-owned rejections.
- `AuthServiceTest`: registration hashing, duplicate email, valid and invalid login behavior.
- `JwtAuthenticationFilterTest`: valid, invalid, and absent Bearer token behavior.
- `GlobalExceptionHandlerTest`: `409`, `401`, `502`, `503`, and `504` status mappings.
- `AuthFlowIntegrationTest`: registration, login, safe response fields, and cross-user topic isolation through the Spring Security filter chain; its transaction is rolled back.
- `NoteFlowIntegrationTest`: important topic creation, AI note generation (`201`, mocked `NoteGenerator`), owner-scoped note CRUD, `400` validation, `504`/`503`/`502` AI failure handling, cross-user isolation (`404`), and topic deletion with child notes through the Spring Security filter chain; its transaction is rolled back.

There are no frontend automated tests in the repository.

## Not implemented architecture modules

Documents/PDF processing, quiz/progress, RAG, pgvector, agent/planner, Moodle/calendar, observability, Docker/CI, caching, background jobs, horizontal scaling, and deployment are planned roadmap modules only. Frontend notes, AI generation, and `Topic.important` UI are implemented for the local Slice 4 scope. The owner has confirmed live AI note generation works with `gemini-flash-latest`; the remaining browser smoke-test coverage (note editing/deletion, topic importance, and failure states) still needs to be recorded.
