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
| `controller` | Defines REST routes and validates request bodies | `AuthController`, `TopicController` |
| `service` | Authentication, authorization, topic business logic, JWT processing | `AuthService`, `TopicService`, `JwtService`, `JwtAuthenticationFilter`, `CustomUserDetailsService` |
| `repository` | JPA database access | `AppUserRepository`, `TopicRepository` |
| `entity` | JPA table mappings | `AppUser`, `Topic` |
| `dto` | API request and response shapes | `RegisterRequest`, `LoginRequest`, `AuthResponse`, `UserResponse`, `TopicRequest`, `TopicResponse` |
| `config` | Spring Security and password encoder beans | `SecurityConfig`, `PasswordConfig` |
| `exception` | Application exceptions and HTTP error mapping | `GlobalExceptionHandler` and custom exceptions |

## Frontend architecture

| Location | Responsibility |
|---|---|
| `frontend/app/login/page.tsx` | Login form and JWT session creation |
| `frontend/app/register/page.tsx` | Registration form and success/error state |
| `frontend/app/topics/page.tsx` | User topic list and create/update/delete interactions |
| `frontend/app/topics/[id]/page.tsx` | Server route wrapper for an individual topic |
| `frontend/components/TopicDetailClient.tsx` | Client-side individual topic retrieval and deletion |
| `frontend/lib/api.ts` | Typed browser requests to the Spring API |
| `frontend/lib/session.ts` | `sessionStorage` token and name helpers |
| `frontend/next.config.ts` | Local API rewrite rule |

The frontend stores the login token in browser `sessionStorage`. It manually adds `Authorization: Bearer <token>` to protected topic requests. This is the current learning/local approach, not the final production authentication design.

## API surface

### Public authentication endpoints

| Method | Path | Request | Response | Current behaviour |
|---|---|---|---|---|
| POST | `/api/auth/register` | `name`, `email`, `password` | `id`, `name`, `email` | Returns 201. Password hash is not returned. |
| POST | `/api/auth/login` | `email`, `password` | `token`, `email`, `name` | Returns a JWT on valid credentials. |

### Authenticated topic endpoints

All topic endpoints require `Authorization: Bearer <JWT>`.

| Method | Path | Request | Response |
|---|---|---|---|
| POST | `/api/topics` | `subject`, `topic` | Topic response |
| GET | `/api/topics` | None | List of current user's topics |
| GET | `/api/topics/{id}` | None | Current user's topic |
| PUT | `/api/topics/{id}` | `subject`, `topic` | Updated topic |
| DELETE | `/api/topics/{id}` | None | Empty successful response |

The controller does not explicitly set success statuses for topic create/delete, so the current default success response is 200 rather than a documented 201/204 API contract.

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
  id              primary key
  name            not null
  email           not null, unique
  password        not null; BCrypt hash

topic
  id              primary key
  subject         not blank
  topic           not blank
  user_id         not null foreign key -> app_users.id
```

Relationship: one `AppUser` can own many `Topic` records. Each `Topic` has a lazy `@ManyToOne` reference to one owner.

The current code has no `Subject` entity/table and no `Note` entity/table. Subject is stored as text on a topic.

## Data configuration

`application.properties` configures PostgreSQL at `jdbc:postgresql://localhost:5432/ai_study_platform`. The database username, password, and JWT signing secret are read from `DB_USERNAME`, `DB_PASSWORD`, and `JWT_SECRET` environment variables. JWT expiration is 86,400,000 milliseconds (24 hours).

Hibernate schema handling is `spring.jpa.hibernate.ddl-auto=update`. No database migration tool is configured.

## Tests present

- `TopicServiceTest`: owner-scoped topic CRUD service behavior.
- `AuthServiceTest`: registration hashing, duplicate email, valid and invalid login behavior.
- `JwtAuthenticationFilterTest`: valid, invalid, and absent Bearer token behavior.
- `GlobalExceptionHandlerTest`: duplicate email and invalid credentials status mapping.
- `AuthFlowIntegrationTest`: registration, login, safe response fields, and cross-user topic isolation through the Spring Security filter chain; its transaction is rolled back.

There are no frontend automated tests in the repository.

## Not implemented architecture modules

Documents/PDF processing, AI generation, notes, quiz/progress, RAG, pgvector, agent/planner, Moodle/calendar, observability, Docker/CI, caching, background jobs, horizontal scaling, and deployment are planned roadmap modules only.
