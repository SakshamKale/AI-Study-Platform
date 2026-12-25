# Phase 5: Syllabus and PDF Processing

## 1. Official goal

The roadmap goal for Phase 5 is to upload a syllabus PDF, extract useful text and topics, and let the user review extracted topics before they are added to the study workspace.

Phase 5 provides the document-ingestion foundation for RAG. RAG chat, embeddings, pgvector retrieval, and answer citations are implemented in Phase 7 and documented in `PHASE-7.md`.

## 2. Slice status

| Slice | Scope | Status |
|---|---|---|
| 1 | Authenticated PDF upload and validation | Implemented and focused-tested |
| 2 | Page-aware PDF text extraction with PDFBox and low-text OCR fallback | Implemented; PDFBox extraction, bounded Gemini Vision OCR fallback, validation, and focused tests are present |
| 3 | Persist document metadata and extracted page text | Implemented and focused-tested |
| 4 | Gemini topic suggestions and human review | Completed and owner-verified |

## 3. Slice 1: PDF upload and validation

### Endpoint

```text
POST /api/syllabi/upload
Content-Type: multipart/form-data
Part: file
Authorization: Bearer <JWT>
```

The endpoint is protected by the existing stateless Spring Security configuration. `SyllabusUploadService` checks that the file is present and non-empty, is no larger than the configured 10 MB limit, and begins with the PDF `%PDF-` signature. The original filename is reduced to a safe filename in the response.

The endpoint returns safe metadata only:

```json
{
  "fileName": "java-syllabus.pdf",
  "contentType": "application/pdf",
  "sizeBytes": 245000,
  "valid": true
}
```

The file is not stored in this slice.

### Error handling

- Invalid or empty PDF: `400 Bad Request`
- Request larger than the multipart limit: `413 Content Too Large`

## 4. Slice 2: Page-aware text extraction

### Endpoint

```text
POST /api/syllabi/extract
Content-Type: multipart/form-data
Part: file
Authorization: Bearer <JWT>
```

`SyllabusExtractionService` validates the upload first and delegates PDF parsing to the `PdfTextExtractor` interface. `PdfBoxTextExtractor` implements that interface with Apache PDFBox 3.0.8 and extracts one normalized text value per page.

The response includes file metadata, page count, total character count, and page-numbered text. Page numbers are preserved because future RAG answers will need reliable source citations.

Current extraction limits:

- Maximum file size: 10 MB
- Maximum pages: 100
- Maximum extracted characters: 200,000
- Maximum low-text OCR pages: 15; PDFs exceeding this are rejected instead of partially OCRed
- Maximum rendered OCR page size: 12,000,000 pixels

PDFs requiring a password or exceeding an extraction/OCR safety limit return `422 Unprocessable Content`. A PDF that opens without a password is accepted even if PDFBox reports it as encrypted. Low-text pages may use bounded Gemini Vision OCR. PDFs that still contain fewer than five readable characters after extraction/OCR return `422`.

## 5. Current execution flow

```text
Browser
  -> POST /api/syllabi/extract with JWT and multipart PDF
  -> Spring Security validates JWT
  -> SyllabusController receives MultipartFile
  -> SyllabusUploadService validates size and PDF signature
  -> PdfBoxTextExtractor opens the PDF and checks the 100-page limit before extracting text
  -> PDFTextStripper extracts each page
  -> SyllabusExtractionService applies the OCR-page limit and invokes OCR only when 15 or fewer pages need it
  -> GeminiPdfPageOcrExtractor checks each page's pixel limit before rendering
  -> SyllabusExtractionResponse returns page-aware text
```

## 6. Database impact

Slices 1–2 do not change the database schema and do not persist uploaded files or extracted text. The existing tables (`app_users`, `topic`, and `notes`) are unchanged.

Slice 3 adds owner-scoped document metadata and page-text persistence. The original PDF binary is not currently planned for storage in PostgreSQL.

## 6A. Slice 3: Persisted documents and pages

### Endpoints

```text
POST /api/syllabi
Content-Type: multipart/form-data
Part: file
Authorization: Bearer <JWT>
```

This endpoint validates and extracts the PDF, then saves one `SyllabusDocument` row and its `SyllabusPage` rows in a single transaction. It returns `201 Created` with the document metadata and page text.

```text
GET /api/syllabi/{id}
Authorization: Bearer <JWT>
```

This endpoint uses an owner-scoped repository lookup. A missing or non-owned document returns `404 Not Found`.

### Tables

`syllabus_documents` stores the authenticated owner, safe filename, content type, byte size, page count, character count, and timestamps. `syllabus_pages` stores one page number and extracted text per row. The document owns its pages through JPA cascade and orphan removal.

The original PDF binary is not stored. The saved page text is the preparation for later topic extraction and RAG ingestion.

## 6B. Slice 4: Gemini topic suggestions and human review

### Endpoint

```text
POST /api/syllabi/{id}/suggest-topics
Content-Type: application/json
Authorization: Bearer <JWT>
```

Request:

```json
{
  "subject": "Java"
}
```

`SyllabusTopicSuggestionService` verifies the authenticated owner with
`findByIdAndUserEmail` before calling `TopicSuggester`. `GeminiTopicSuggester`
sends the stored page text to Gemini as untrusted source material and requests a
JSON array containing syllabus-level unit/practical topic names and source page
numbers. The prompt selects one primary hierarchy (units/modules first, then
practicals, then problem-solving units) and prefers one suggestion per selected
entry instead of one suggestion per sub-concept. The response
is validated for blank values, duplicate topic names, and page references that
do not exist in the stored document.

The endpoint returns temporary suggestions. It does not save topics. The
frontend displays the suggestions for editing and selection, then saves each
approved topic through the existing `POST /api/topics` endpoint using the
subject currently open in the UI.

Invalid individual Gemini suggestions are skipped while valid items are kept;
the request fails if no usable suggestions remain. If Gemini fails after the
document is saved, the frontend keeps its document ID and subject in
`sessionStorage` and offers a retry through this endpoint, including after a
page refresh. The retry record is cleared after suggestions succeed or the user
clears it. Clearing retry state does not delete the saved extracted text.

### Slice 4 execution flow

```text
Subject page
  -> user selects a PDF
  -> POST /api/syllabi
  -> syllabus_documents + syllabus_pages are saved
  -> POST /api/syllabi/{id}/suggest-topics with the subject name
  -> owner-scoped SyllabusTopicSuggestionService
  -> GeminiTopicSuggester
  -> validated temporary suggestions
  -> user edits/selects suggestions
  -> existing POST /api/topics for each approved topic
```

No new database table or subject column was added. The current subject is
frontend workflow context; only approved topics are persisted.
Sanitized filenames longer than 255 characters are rejected with `400 Bad
Request`, matching the database column limit. When all approved topics already
exist, the frontend says that no new topics were added.

## 7. Security and trust boundaries

- Upload and extraction routes require a JWT.
- The backend, not the frontend, determines the authenticated user.
- Filenames and client-provided content types are not trusted as proof that a file is a PDF.
- Uploaded content is treated as untrusted input.
- PDF contents are not logged or returned in error messages outside the intended extraction response.
- Gemini Vision may be called in Slice 2 only for bounded low-text page OCR.
- Slice 4 sends only the authenticated user's stored page text to Gemini and
  never exposes the API key to the frontend.

## 8. Tests and verification

The initial Slice 1–2 focused command was run with JDK 23:

```text
Tests run: 20
Failures: 0
Errors: 0
Skipped: 0
BUILD SUCCESS
```

The run covered:

- `SyllabusControllerTest`: 2 tests
- `GlobalExceptionHandlerTest`: 10 tests
- `SyllabusExtractionServiceTest`: 4 tests
- `SyllabusUploadServiceTest`: 4 tests

At the time of this historical focused run, `PdfBoxTextExtractorTest` was not included; it was covered by later verification. The Mockito dynamic-agent messages shown during the test run were warnings, not test failures.

After Slice 3 was implemented, the following focused command was run with JDK 23:

```text
Tests run: 27
Failures: 0
Errors: 0
Skipped: 0
BUILD SUCCESS
```

That run covered `SyllabusControllerTest` (4), `GlobalExceptionHandlerTest` (11), `SyllabusDocumentServiceTest` (4), `SyllabusExtractionServiceTest` (4), and `SyllabusUploadServiceTest` (4). The Mockito dynamic-agent messages were warnings only. `PdfBoxTextExtractorTest` and `SyllabusPersistenceFlowIntegrationTest` were not included in that command; both were included in the later full suite recorded below.

The full Maven suite after the reliability fixes passed under JDK 23 with local
PostgreSQL available on 2026-12-23: 111 tests, 0 failures, 0 errors, and 0
skipped. The focused PDF/Gemini suite passed 35 tests. Frontend `npm run lint`
and `npm run build` passed. The retry-after-refresh flow has not yet been
manually exercised in a live browser.

## 9. Outside Phase 5 scope

- Embeddings and pgvector retrieval (implemented in Phase 7)
- RAG chat and citations (implemented in Phase 7)
- Permanent syllabus-to-subject association

## 10. Completion and next phase

Phase 5 is complete. The delivered scope includes authenticated PDF validation, page-aware PDFBox extraction, bounded Gemini Vision OCR for low-text scanned pages, owner-scoped document and page-text persistence, Gemini topic suggestions, retry after suggestion failures, and frontend review before approved topics are saved. Safety limits reject over-limit PDFs rather than silently returning suggestions from incomplete extraction.

The topic prompt selects a primary syllabus hierarchy (units/modules, then practicals, then problem-solving units) and avoids creating a separate topic for every sub-concept. The owner verified that generated topics match the syllabus unit/practical structure. The reliability-fix verification recorded 111 passing backend tests and passing frontend lint/build; no new live Gemini latency measurement was taken.

The original Phase 5 implementation was committed on `main` as `b8106e6`.
These reliability follow-up changes are currently uncommitted. The next roadmap
work is Phase 6: quiz and flashcard generation, recording attempts, and tracking
scores. RAG, embeddings, and pgvector are implemented in Phase 7; see `PHASE-7.md` for the current implementation and verification status.
