# Technical Decisions

## Current decisions

| Decision | Current implementation | Reasoning |
|---|---|---|
| Modular monolith direction | One Spring Boot backend with a separate Next.js frontend | The roadmap prefers a simple system that is easier to understand, test, and deploy. Logical modules can be added without premature microservices. |
| Layered backend | Controller -> service -> repository -> PostgreSQL | Separates HTTP handling, business/security rules, and persistence responsibilities. |
| PostgreSQL and JPA | PostgreSQL with Spring Data JPA and Hibernate | A relational database fits users and owned study data. JPA provides repository-based persistence for the current scale. |
| DTO-based APIs | Request/response DTOs rather than direct entity responses | Controls public API shape and avoids returning sensitive entity fields such as password hashes. |
| BCrypt passwords | `BCryptPasswordEncoder` hashes user passwords | Passwords must not be stored in plain text. BCrypt is designed for password hashing. |
| Stateless JWT security | Signed JWT with email subject and 24-hour expiry | The backend does not keep a server session; each protected request carries its identity. |
| Backend authorization | Topic repositories query by owner email | Frontend checks are not security. The database query itself limits access to the authenticated user. |
| Hide non-owned topics as not found | Owner-scoped lookup returns `TopicNotFoundException` | Avoids revealing whether another user's topic ID exists. |
| Environment-based secrets | Database credentials and JWT secret use environment variables | Prevents credentials from being committed to source control. |
| Local API proxy | Next.js forwards `/backend-api/*` to Spring Boot | Lets browser requests work locally without adding a backend CORS policy yet. |
| Temporary token storage | Frontend uses `sessionStorage` | It makes the Bearer-token flow easy to learn and clears when the browser tab closes. It is not the final production approach. |
| Hibernate schema update | `ddl-auto=update` | Convenient for early local development. A migration tool is required before production database management. |
| Phase 1 scope narrowed | `subject` remains text on `Topic`; no independent `Subject` model; `Note` built in Phase 4 | An independent Subject model is deferred until needed. Note persistence and endpoints were moved into Phase 4 Slice 1 alongside planned AI Notes Generation. |
| Subject-grouped UI without Subject table | `/topics` groups owned topics by exact `subject` string; `/subjects?name=...` lists/adds topics for that subject; new subjects stay temporary in the UI until their first topic is saved | Avoids repeating the subject name per topic without adding a `Subject` database table; preserves exact spelling (`Java` vs `java`); draft subjects avoid empty unowned DB tables. |
| Atomic subject rename endpoint | `PUT /api/topics/subjects/rename` updates all matching owned topics inside one `@Transactional` call and rejects conflicts (`409`) if the target subject already exists | Prevents partial subject splits from looped single-topic `PUT` calls and avoids silent accidental merges; subject deletion remains omitted pending explicit confirmation of cascade scope. |
| Multiple structured notes per topic | `notes` table stores `title`, `summary`, `key_concepts_json`, `examples_json`, `practice_questions_json`, optional `diagram`, `source`, and timestamps | Supports both `MANUAL` and `AI` notes per topic, preserves `source` on edits, and avoids extra `@ElementCollection` join tables by storing validated list fields as JSON text via Jackson 3 (`tools.jackson.databind.ObjectMapper`). |
| Topic `important` flag & child-note cleanup | `Topic.important` defaults to `false`; `@Transactional TopicService.deleteTopic` deletes owned child notes before deleting the topic | Allows marking important topics without breaking existing requests or existing PostgreSQL rows, and prevents foreign-key errors when deleting topics that contain notes. |
| Phase 4 AI provider & client | **Gemini API** (`GEMINI_API_KEY`, configured as `gemini-flash-latest`) via Spring `RestClient` behind `NoteGenerator` (wired into `POST /api/topics/{topicId}/notes/generate` in Slice 3); AI video/image URLs excluded | `RestClient` keeps zero extra dependencies and gives explicit control over connect/read timeouts (`5s`/`12s`), bounded retries (`1`), `thinkingBudget=0` (avoiding 30s+ latency/thinking-token spikes under the Next.js dev proxy), structured JSON validation (`NoteValidationConstants` + Jakarta `Validator`), nullable Mermaid `diagram` schema, and safe `502`/`503`/`504` error mapping. `gemini-2.5-flash` returned `404 Not Found` for this project while `gemini-flash-latest` succeeded, so the model remains configuration-driven. Excluding AI-generated URLs avoids hallucinated links, while optional Mermaid `diagram` text covers diagrams. |
| Safe Gemini diagnostics | `GeminiNoteGenerator` logs only exception types, retry attempts, and HTTP status codes; it does not log API keys or upstream response bodies | The public API keeps safe generic error messages, while local logs provide enough information to distinguish HTTP, network, and validation failures during development. |
| Mermaid diagram display | The frontend displays AI Mermaid output as escaped raw text in a code block | This keeps the initial UI safe and avoids adding a renderer dependency before a measured need exists. |
| No premature infrastructure | No Redis, queues, microservices, Kubernetes, or dedicated vector database | The roadmap requires a measured reason before introducing operational complexity. |

## Future decisions not yet made

- Remaining live browser verification for Slice 4 (note persistence/edit/delete, topic importance, and AI failure states), plus deciding if a frontend Mermaid renderer package is needed later.
- Production browser authentication design: secure HttpOnly cookies and CSRF protection are planned, but not designed.
- Database migration tool choice.
- Deployment target, domain, secret manager, monitoring stack, and backup strategy.
- When pgvector, Redis, an async job table, a queue, or a separate AI worker becomes necessary.
