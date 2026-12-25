# Phase 7: RAG PDF Chat

## Goal

Let an authenticated learner ask a question across their saved syllabus PDFs.
The answer should use relevant PDF passages and show which file and page support
it. Retrieval and citation checks stay in backend code, and every search is
restricted to the authenticated user's documents.

## Approved product scope

- Chat searches all PDFs saved by the signed-in user; the user does not choose a
  PDF for each question.
- Use Gemini embeddings and PostgreSQL pgvector, already enabled in the
  `ai_study_platform` database.
- Chat is temporary. Messages are not stored in PostgreSQL and clear when the
  user leaves or refreshes the chat page.
- Existing single-PDF chat API remains available.
- No permanent syllabus-to-subject association, new vector database, or
  background embedding worker is part of this phase.

## Implemented architecture

### PDF chunks and embeddings

When a saved syllabus document is created, its nonblank page text is split into
chunks of up to 1,000 characters with 150 characters of overlap. Each chunk
keeps the document ID, page number, and chunk order. This gives retrieval enough
context around boundaries and preserves the information needed for citations.

`SyllabusChunk` maps to `syllabus_chunks`. Its `embedding` is a nullable
`vector(768)` value. `GeminiEmbeddingClient` uses the configured
`gemini-embedding-2` model, 768 dimensions, and batches of 32. On first chat,
`SyllabusEmbeddingService` creates and saves embeddings for missing chunks from
all of the user's saved PDFs. Later questions reuse the saved vectors.

### Chat endpoints

All routes require the existing JWT.

| Method | Path | Behavior |
|---|---|---|
| POST | `/api/syllabi/chat` | Search all saved PDFs owned by the signed-in user and return an answer plus citations |
| POST | `/api/syllabi/{id}/chat` | Search one owned PDF and return an answer plus citations |

Request:

```json
{ "question": "What does the syllabus say about inheritance?" }
```

Response shape:

```json
{
  "answer": "...",
  "citations": [
    { "fileName": "java-syllabus.pdf", "pageNumber": 4 }
  ]
}
```

The UI is at `/chat`, linked from the subjects page. It displays the answer and
source filename/page for each citation.

## Request flow

```text
User asks a question in /chat; browser adds JWT
  -> POST /api/syllabi/chat
  -> SyllabusChatService gets the authenticated user's email
  -> SyllabusEmbeddingService creates any missing embeddings for owned PDFs
  -> GeminiEmbeddingClient embeds the question
  -> SyllabusChunkRepository searches up to 5 nearest chunks for that email
  -> GeminiSyllabusAnswerGenerator gets the question and retrieved passages
  -> generated answer is validated
  -> backend maps only retrieved chunk IDs to their file and page
  -> frontend displays answer and citations
```

If the user has no saved PDFs, the API returns an upload-first message without
calling the embedding model. If retrieval finds no relevant passages, the API
returns a safe no-evidence message. PDF contents and the question are treated
as untrusted data in the model prompt. The model cannot decide ownership, and
the server ignores citations that do not refer to retrieved chunk IDs.

## Database relationships

```text
app_users 1 ─── * syllabus_documents
syllabus_documents 1 ─── * syllabus_pages
syllabus_documents 1 ─── * syllabus_chunks
syllabus_chunks.embedding -> pgvector vector(768), nullable until prepared
```

The original PDF binary and chat messages are not stored. Existing
`ddl-auto=update` handles the local table/column shape; pgvector must be
installed and `CREATE EXTENSION vector` must already have been run in the
database. No dedicated vector database or migration tool was added.

## Trade-offs and current limits

- The first question can take longer because missing embeddings are prepared
  synchronously for all of the user's saved PDFs. This avoids a background job
  system but means latency grows with PDF count and size.
- Retrieval is a fixed top-five cosine-distance search. There is no reranker,
  retrieval-quality dataset, or measured tuning yet; those belong in later
  evaluation work.
- Chat history is temporary and cannot be resumed after a refresh.
- Automated integration tests mock Gemini. They verify API, owner isolation,
  retrieval wiring, and citation mapping, but do not establish live provider
  quality or latency.

## Verification evidence

On 2026-12-25, using JDK 23 and local PostgreSQL:

- `./mvnw test` (Windows command: `.\mvnw.cmd test` from the backend repository root):
  167 tests, 0 failures, 0 errors, and 0 skipped; `BUILD SUCCESS`.
- `npm run lint` in `frontend/`: passed.
- `npm run build` in `frontend/`: passed and included the `/chat` route.
- `git diff --check`: passed; Git reported only normal LF/CRLF conversion
  warnings.

Automated coverage includes embedding response validation, missing-embedding
preparation, empty saved-PDF behavior, owner-scoped multi-PDF retrieval, use of
a matching chunk from a user's second PDF, citation filtering, and the
authenticated controller flow. Gemini adapters are mocked in the integration
tests.

## Phase completion status

Implementation and automated verification are complete. Phase 7 remains open
until a live browser smoke test confirms chat across at least two saved PDFs
with Gemini and checks the no-saved-PDF response, then the owner reviews and
creates a clean Git commit. No live Gemini latency or answer-quality result is
claimed here.

## Next phase

After Phase 7 is closed, Phase 8 is the bounded Study Coach agent. It should use
explicitly authorized tools, a hard step limit, and user approval before any
write action, as required by the official roadmap.
