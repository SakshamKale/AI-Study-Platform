# Phase 4: AI Notes Generation (Slices 1–4 Implemented)

## 1. Overview

Phase 4 adds structured study notes per topic and AI-assisted note generation using the **Gemini API** through Spring `RestClient` behind a `NoteGenerator` interface.

To keep changes small and reviewable, Phase 4 is split into 4 slices:

1. **Slice 1 (Implemented)**: `Note` persistence (`notes` table), owner-scoped `Note` CRUD APIs, `Topic.important` flag, child-note cleanup on topic deletion, and unit/integration tests.
2. **Slice 2 (Implemented)**: `AiProperties`, `NoteGenerator` interface, `NoteValidationConstants`, `GeneratedNotePayload` validation, `GeminiNoteGenerator` (`RestClient` with connect/read timeouts, bounded retries, prompt delimiting, JSON parsing + Jakarta `Validator`), AI exceptions (`502`/`503`/`504`), and `MockRestServiceServer` failure tests.
3. **Slice 3 (Implemented)**: Wired `POST /api/topics/{topicId}/notes/generate` in `NoteService` and `NoteController` with ownership check before AI invocation, added `"nullable": true` + `"null"` string normalization for `diagram` in `GeminiNoteGenerator`, and added unit + `MockMvc` integration tests.
4. **Slice 4 (Implemented)**: Frontend UI in `frontend/lib/api.ts`, `frontend/app/topics/page.tsx`, `frontend/components/TopicDetailClient.tsx`, and `frontend/app/globals.css` (topic `important` display/toggle, **Generate notes with AI** button, loading/error/notice states, structured note display, raw Mermaid diagram block, and inline note edit/delete), plus `gemini-flash-latest`, `30000ms` read timeout, and safe SLF4J diagnostic logging in `GeminiNoteGenerator`.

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

## 3. Slice 2 Implemented Scope (AI Client, Validation & Failure Handling)

### Configuration & properties

- `application.properties` defines `ai.gemini.*` settings with an empty default API key (`ai.gemini.api-key=${GEMINI_API_KEY:}`) so existing Spring context tests boot without a live key:
  - `model=gemini-flash-latest` (updated from `gemini-2.5-flash` after `404 Not Found` for this project; configuration-driven)
  - `base-url=https://generativelanguage.googleapis.com`
  - `connect-timeout-ms=5000`, `read-timeout-ms=30000`
  - `max-retries=2`, `retry-delay-ms=500`, `max-output-tokens=2048`
- `AiProperties` (`src/main/java/com/saksham/Aistudyplatform/ai/AiProperties.java`) binds `ai.gemini.*` configuration as a Spring component.

### Shared validation & structured AI payload

- `NoteValidationConstants` centralizes field limits (`TITLE_MAX=200`, `SUMMARY_MAX=5000`, `LIST_MAX_ITEMS=20`, `LIST_ITEM_MAX=500`, `DIAGRAM_MAX=10000`) shared by both `NoteRequest` and `GeneratedNotePayload`.
- `GeneratedNotePayload` defines the validated AI output contract (`title`, `summary`, `keyConcepts`, `examples`, `practiceQuestions`, and optional `diagram` normalized to `null` when blank).

### `NoteGenerator` & `GeminiNoteGenerator`

- `NoteGenerator` (`src/main/java/com/saksham/Aistudyplatform/ai/NoteGenerator.java`) exposes `GeneratedNotePayload generate(String subject, String topic)`.
- `GeminiNoteGenerator` (`src/main/java/com/saksham/Aistudyplatform/ai/GeminiNoteGenerator.java`):
  - Configures `SimpleClientHttpRequestFactory` connect/read timeouts on the injected `RestClient.Builder` and calls `restClientBuilder.build()` per request so `MockRestServiceServer` can bind in unit tests.
  - Rejects blank `ai.gemini.api-key` immediately with `AiGenerationException` before any HTTP call.
  - Sends `POST {baseUrl}/v1beta/models/{model}:generateContent` with the `x-goog-api-key` header (not in the URL).
  - Escapes `<` / `>` and wraps `subject` and `topic` inside `<subject>` / `<topic>` delimiters as untrusted data, requesting structured JSON (`responseMimeType: "application/json"` + `responseSchema`, `maxOutputTokens`).
  - Retries up to `maxRetries` (waiting `retryDelayMs`) only on transient `429`, `5xx`, or `ResourceAccessException` network/timeout failures; fails immediately without retry on non-429 `4xx` errors (`400`, `401`, etc.).
  - Extracts `candidates[0].content.parts[0].text`, strips optional ```` ```mermaid ```` fences from `diagram` (normalizing blank or literal `"null"` strings to `null`), parses JSON via Jackson 3 `tools.jackson.databind.ObjectMapper`, and validates with Jakarta `Validator`.
  - Marks `diagram` with `"nullable": true` in `responseSchema()` so Gemini's OpenAPI schema allows explicit `null` when no diagram is needed.
  - Logs safe SLF4J warnings on failures (attempt count, HTTP status, exception type) without logging API keys, prompts, or upstream bodies.

### Exception handling

- `GlobalExceptionHandler` maps:
  - `AiGenerationException` -> `502 Bad Gateway` (`"AI note generation failed"`, hiding upstream details/keys)
  - `AiRateLimitException` -> `503 Service Unavailable` (`"AI service is busy, please try again in a moment"`)
  - `AiTimeoutException` -> `504 Gateway Timeout` (`"AI service timed out, please try again"`)

---

## 4. Slice 3 Implemented Scope (AI Note Generation Endpoint)

- `NoteController` adds `POST /api/topics/{topicId}/notes/generate` (`@ResponseStatus(HttpStatus.CREATED)`), returning `NoteResponse`.
- `NoteService.generateNote(Long topicId)` (`@Transactional`):
  1. Reads the authenticated user's email from `SecurityContextHolder`.
  2. Verifies topic ownership via `findOwnedTopic(topicId, email)` **before** calling `NoteGenerator` (`TopicNotFoundException` -> `404 Not Found` if missing or owned by another user).
  3. Calls `noteGenerator.generate(topic.getSubject(), topic.getTopic())`.
  4. Saves the validated `GeneratedNotePayload` as a `Note` with `source = NoteSource.AI`, `topic`, and `user = topic.getUser()`, returning `NoteResponse`.
  5. If `NoteGenerator` throws `AiGenerationException` (`502`), `AiRateLimitException` (`503`), or `AiTimeoutException` (`504`), the exception propagates cleanly and no `Note` row is persisted.

---

## 5. Slice 4 Implemented Scope (Frontend UI & Live Config Refinement)

- **`frontend/lib/api.ts`**: Adds `important` on `Topic`/`TopicInput`, `Note`/`NoteInput`/`NoteSource` types, and `getNotes`, `generateNote`, `updateNote`, `deleteNote`.
- **`frontend/app/topics/page.tsx`**: Displays the `★ Important` badge on topic cards and adds a `"Mark as important"` checkbox in the create/edit topic form.
- **`frontend/components/TopicDetailClient.tsx` & `frontend/app/globals.css`**:
  - Loads topic and saved notes in parallel (`Promise.all([getTopic, getNotes])`).
  - Adds a `"★ Important"` / `"☆ Mark important"` toggle button (`updateTopic`).
  - Adds `"Generate notes with AI"` and empty-state CTA buttons with loading (`Generating…`), success notice, and error states (redirecting to `/login` on unauthorized responses).
  - Displays structured notes (`Summary`, `Key concepts`, `Examples`, `Practice questions`, optional raw Mermaid `diagram` in `<pre>`, and `AI generated` / `Manual note` source badge) plus inline editing (`PUT /api/notes/{noteId}`), note deletion (`DELETE /api/notes/{noteId}`), and topic deletion confirmation warning that notes will also be deleted.

---

## 6. Verification Evidence (Slices 1–4)

Surefire reports in `target/surefire-reports/` record 50 passing tests across 9 test classes (0 failures, 0 errors, 0 skipped):

- `GeminiNoteGeneratorTest` (12 tests, `MockRestServiceServer`): valid payload with diagram, `null`/blank/`"null"` diagram normalization, `503` retry recovery, exhausted `503`, exhausted `429`, immediate failure on `401` and `400` with no retries, `SocketTimeoutException` retry exhaustion (`AiTimeoutException`), malformed JSON and missing candidates, Bean Validation failure, and blank API key failing with zero HTTP calls.
- `NoteServiceTest` (11 tests): owner-scoped manual note CRUD, `generateNote` saving `NoteSource.AI`, rejecting missing/non-owned topic before calling `NoteGenerator`, propagating AI failures without saving, preserving `NoteSource` on update, and rejecting missing/non-owned notes.
- `NoteFlowIntegrationTest` (1 test): end-to-end `MockMvc` + Spring Security + PostgreSQL rollback test (with `@MockitoBean NoteGenerator`) covering important topic creation, AI note generation (`201`, `source == "AI"`), manual note CRUD, `400` validation errors, `504`/`503`/`502` AI error mappings leaving DB count unchanged, `404` cross-user isolation for User B (including never invoking `NoteGenerator`), and deleting a topic that has saved notes.
- `GlobalExceptionHandlerTest` (5 tests): existing `409`/`401` plus `502`, `503`, and `504` AI error mappings.
- `TopicServiceTest` (11 tests): owner-scoped CRUD, `important` default/update behavior, and ordered `deleteByTopicIdAndUserEmail` -> `topicRepository.delete` cleanup.
- Existing tests: `AuthServiceTest` (5), `JwtAuthenticationFilterTest` (3), `AuthFlowIntegrationTest` (1), `AistudyplatformApplicationTests` (1).

Frontend verification:
- `npm run lint` and `npm run build` passed cleanly after Slice 4.
- Live AI generation in the browser with `gemini-flash-latest` was confirmed by the project owner.

---

## 7. Remaining Verification Before Closing Phase 4

- Confirm the remaining Slice 4 browser scenarios (note editing, note deletion, topic importance toggling, topic deletion with notes, and AI failure handling).
