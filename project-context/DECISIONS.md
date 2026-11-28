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
| Phase 1 scope narrowed | `subject` remains text on `Topic`; no Note model or endpoints in Phase 1 | An independent Subject model is deferred until needed. Note persistence and endpoints will be built with Phase 4 AI Notes Generation, where they are required for generated notes. |
| No premature infrastructure | No Redis, queues, microservices, Kubernetes, or dedicated vector database | The roadmap requires a measured reason before introducing operational complexity. |

## Future decisions not yet made

- The provider and client strategy for AI Notes Generation.
- Whether to use Ollama locally, a hosted model API, or both.
- Structured note output schema and validation library.
- Production browser authentication design: secure HttpOnly cookies and CSRF protection are planned, but not designed.
- Database migration tool choice.
- Deployment target, domain, secret manager, monitoring stack, and backup strategy.
- When pgvector, Redis, an async job table, a queue, or a separate AI worker becomes necessary.
