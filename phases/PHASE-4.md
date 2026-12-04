# Phase 4: AI Notes Generation (In Progress — Slice 1 Complete)

## 1. Overview

Phase 4 adds structured study notes per topic and AI-assisted note generation using the **Gemini API** through Spring `RestClient` behind a `NoteGenerator` interface.

To keep changes small and reviewable, Phase 4 is split into 4 slices:

1. **Slice 1 (Implemented)**: `Note` persistence (`notes` table), owner-scoped `Note` CRUD APIs, `Topic.important` flag, child-note cleanup on topic deletion, and unit/integration tests.
2. **Slice 2 (Planned)**: `AiProperties`, `NoteGenerator` interface, `GeneratedNotePayload` validation, and `GeminiNoteGenerator` (`RestClient` with connect/read timeouts, bounded retries, and `MockRestServiceServer` failure tests).
3. **Slice 3 (Planned)**: Wire `POST /api/topics/{topicId}/notes/generate` in `NoteService` and `NoteController` with unit and integration tests.
4. **Slice 4 (Planned)**: Frontend UI in `frontend/lib/api.ts` and `frontend/components/TopicDetailClient.tsx` (generate notes button, loading/error states, structured note display, edit/delete, and topic `important` support).

---

## 2. Slice 1 Implemented Scope

### Topic updates

- `Topic` (`src/main/java/com/saksham/Aistudyplatform/entity/Topic.java`) adds `important` (`boolean`, default `false`, mapped with `@Column(nullable = false, columnDefinition = "boolean not null default false")`).
- `TopicRequest` adds optional `Boolean important` so existing payloads that omit `important` continue to work.
- `TopicResponse` exposes `boolean important`.
- `TopicService.createTopic` sets `important` to `Boolean.TRUE.equals(request.getImportant())`.
- `TopicService.updateTopic` updates `important` only when `request.getImportant() != null`.
- `TopicService.deleteTopic` is marked `@Transactional` and calls `noteRepository.deleteByTopicIdAndUserEmail(id, email)` before deleting the topic so child notes do not trigger a PostgreSQL foreign-key error.

### Note entity and table

- `Note` (`src/main/java/com/saksham/Aistudyplatform/entity/Note.java`) maps to table `notes` with:
  - `id` (`Long`, identity primary key)
  - `topic` (`@ManyToOne(fetch = FetchType.LAZY)`, `topic_id` foreign key -> `topic.id`)
  - `user` (`@ManyToOne(fetch = FetchType.LAZY)`, `user_id` foreign key -> `app_users.id`)
  - `title` (`VARCHAR(200)`, not null)
  - `summary` (`TEXT`, not null)
  - `key_concepts_json` (`TEXT`, not null)
  - `examples_json` (`TEXT`, not null)
  - `practice_questions_json` (`TEXT`, not null)
  - `diagram` (`TEXT`, nullable — reserved for optional Mermaid diagram text)
  - `source` (`NoteSource` enum: `MANUAL` or `AI`, stored as `VARCHAR(20)`)
  - `created_at` and `updated_at` (`Instant`, managed by `@PrePersist` and `@PreUpdate`)

### Service, validation, and serialization

- `NoteService` reads the authenticated user's email from `SecurityContextHolder`, checks topic ownership (`topicRepository.findByIdAndUserEmail`) before creating or listing notes for a topic, and checks note ownership (`noteRepository.findByIdAndUserEmail`) before reading, updating, or deleting a single note.
- Missing or non-owned topics throw `TopicNotFoundException` (`404 Not Found`); missing or non-owned notes throw `NoteNotFoundException` (`404 Not Found` via `GlobalExceptionHandler`).
- `NoteService` serializes/deserializes `keyConcepts`, `examples`, and `practiceQuestions` JSON arrays in `TEXT` columns using Spring Boot 4's Jackson 3 `tools.jackson.databind.ObjectMapper`.
- `NoteRequest` validates `title` (`@NotBlank`, max 200), `summary` (`@NotBlank`, max 5000), `keyConcepts` / `examples` / `practiceQuestions` (`@NotEmpty`, max 20 items, each `@NotBlank` and max 500), and optional `diagram` (max 10000; blank strings are normalized to `null`).
- `NoteService.updateNote` updates note fields while preserving the original `NoteSource`.

### Authenticated Note endpoints

All endpoints require `Authorization: Bearer <JWT>`:

| Method | Path | Behaviour | Status |
|---|---|---|---|
| `POST` | `/api/topics/{topicId}/notes` | Create a `MANUAL` note under an owned topic | `201 Created` |
| `GET` | `/api/topics/{topicId}/notes` | List notes for an owned topic (`updatedAt` descending) | `200 OK` |
| `GET` | `/api/notes/{noteId}` | Get one owned note | `200 OK` |
| `PUT` | `/api/notes/{noteId}` | Update an owned note (preserves original `source`) | `200 OK` |
| `DELETE` | `/api/notes/{noteId}` | Delete an owned note | `204 No Content` |

---

## 3. Slice 1 Verification Evidence

Surefire reports in `target/surefire-reports/` record 32 passing tests across 8 test classes (0 failures, 0 errors, 0 skipped):

- `TopicServiceTest` (11 tests): owner-scoped CRUD, `important` default/update behavior, and ordered `deleteByTopicIdAndUserEmail` -> `topicRepository.delete` cleanup.
- `NoteServiceTest` (8 tests): owner-scoped note CRUD, preserving `NoteSource` on update, and rejecting missing/non-owned topics and notes.
- `NoteFlowIntegrationTest` (1 test): end-to-end `MockMvc` + Spring Security + PostgreSQL rollback test covering important topic creation, note CRUD, `400` validation errors, `404` cross-user isolation for User B, and deleting a topic that has saved notes.
- Existing tests: `AuthServiceTest` (5), `JwtAuthenticationFilterTest` (3), `GlobalExceptionHandlerTest` (2), `AuthFlowIntegrationTest` (1), `AistudyplatformApplicationTests` (1).

---

## 4. Remaining Planned Work (Not Yet Implemented)

- **Slice 2**: Gemini `RestClient` integration behind `NoteGenerator`, explicit connect/read timeouts, bounded transient retries, `GeneratedNotePayload` Bean Validation, and `502`/`504` error handling.
- **Slice 3**: `POST /api/topics/{topicId}/notes/generate` endpoint and tests.
- **Slice 4**: Frontend UI for AI note generation, structured note viewing/editing/deleting, and topic `important` toggle/display.
