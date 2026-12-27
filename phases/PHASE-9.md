# Phase 9: Moodle Study Import and Conversational Planner

## Goal

Let a learner connect a Moodle site with its URL and web-service token, import accessible course material, and ask for an exam study plan in ordinary language. Moodle access is read-only. This phase is planned and not implemented.

## Product rules

- The learner provides a Moodle site URL and web-service token. The app never asks for a Moodle password or browser session URL.
- Moodle administrators must enable the required web services and read functions. The app imports only courses and resources available to that Moodle user.
- Accept public HTTPS Moodle addresses. Reject localhost, private, link-local, metadata, and unsafe redirect destinations.
- A Moodle course becomes an app subject. The existing `Topic.subject` text field is used. This phase does not add a `Subject` table.
- The course syllabus is used to identify units and their listed topics. Each syllabus unit becomes an app topic under the course subject.
- Moodle sections, descriptions, activity names, descriptions, and resource links provide organization and context for imported material. Sections do not automatically become extra topics when syllabus units are available.
- Repeated imports use Moodle source identifiers and do not create duplicate subjects, units, or files.
- Download accessible PDF, DOCX, PPTX, and XLSX files with bounded file and extracted-text limits. Reuse the existing PDF safety rules. Report unsupported or inaccessible files.
- The syllabus file provides unit context. Other course files are reference material for unit chat. Reference text is chunked for RAG. The full course files are not sent to Gemini for note generation.
- Generate a note on demand from the selected unit name and syllabus-listed topics. Unit chat retrieves relevant chunks from that course's reference material.
- The Moodle token stays in memory during one import and is discarded afterward. A later import requires reconnecting. Local imported content remains after disconnect.
- Large imports run as background jobs with progress and imported/skipped reports.
- The learner types free-time information in the planner chat box. The exam timetable can be typed or supplied as one uploaded image. Gemini extracts planning details, and backend validation remains authoritative.
- The generated plan remains an unsaved draft until the learner reviews it and uses the existing Save action. Voice input is deferred until a transcription technology is selected.
- The app does not write to Moodle and does not import grades, assignment submissions, quiz attempts, private messages, or other learner records.

## Slices

| Slice | Scope | Status |
|---|---|---|
| 1 | Moodle connection form, public HTTPS validation, token verification, and setup/error messages | Planned |
| 2 | Course import and subject mapping, with Moodle sections retained as resource organization | Planned |
| 3 | Syllabus detection, unit extraction, and creation of unit topics under the course subject | Planned |
| 4 | PDF, DOCX, PPTX, and XLSX download and extraction, with syllabus/reference roles and RAG chunking | Planned |
| 5 | Background import job, progress polling, imported/skipped report, and token discard | Planned |
| 6 | On-demand unit notes from unit name and syllabus topics, plus course-scoped unit chat | Planned |
| 7 | Typed free-time and exam-timetable text parsing integrated with the existing validated planner | Planned |
| 8 | Exam timetable image extraction, correction of extracted details, and continuation through Slice 7 | Planned |

## Import flow

```text
Learner enters Moodle URL and token
  -> backend validates the public host and read access
  -> backend starts an owner-scoped import job
  -> courses become subjects
  -> syllabus units become topics under each subject
  -> sections organize the course resources
  -> supported files are extracted
  -> reference files are chunked for course-scoped RAG
  -> frontend shows progress and imported/skipped results
  -> token is discarded
```

## Planner and study flow

```text
Learner types free time and preferences
  -> learner types an exam timetable or uploads one timetable image
  -> Gemini extracts exam subjects, dates, units, and availability
  -> backend validates dates and matches units to owned topics
  -> learner corrects missing or incorrect extracted details
  -> existing planner returns an unsaved draft
  -> learner reviews and saves the plan
```

Note generation receives the selected unit name and syllabus-listed topics. Unit chat receives only retrieved text passages from reference files for that course. Embedding vectors are used for retrieval and are not sent to the answer-generation prompt.

## API and data direction

The exact DTOs will be designed at the start of each slice. The planned capabilities are:

- An authenticated connection-check endpoint that receives the URL and token and returns site and permission status without returning the token.
- Authenticated import start and owner-scoped import-status endpoints that return a job ID, progress, and imported/skipped report.
- Course/source records that retain Moodle identifiers for idempotent imports.
- Reuse or extend the existing syllabus document, page, and chunk flow for extracted Moodle files, with source metadata and syllabus/reference roles.
- A planner-input endpoint that accepts free-time text and either timetable text or an image, then returns the existing unsaved draft shape.

Exact Moodle functions, file-download settings, entity relationships, Office parser versions, and image limits must be verified before implementation. Moodle tokens must never be persisted or logged.

## Security and reliability

- Scope every import job, course, file, topic, and chat retrieval to the authenticated app user.
- Send the token only to the verified Moodle host over HTTPS. Do not put it in URLs, browser storage, logs, errors, or reports.
- Treat Moodle descriptions, downloaded files, extracted text, timetable images, and model output as untrusted input.
- Revalidate redirect destinations and protect server-side requests against private-network access.
- Apply file, page, OCR, render-pixel, extracted-text, and total-import limits. Report skipped resources clearly.
- Validate AI output and topic ownership in backend code before returning or saving study content or plans.
- Make repeated imports idempotent and report partial failures. Keep external calls outside long database transactions.

## Tests and completion

- Test connection success and failure, missing Moodle permissions, blocked URLs, unsafe redirects, and token redaction.
- Test course-to-subject mapping, syllabus-unit-to-topic mapping, section organization, repeated imports, owner isolation, and partial failures.
- Test supported and unsupported files, parser failures, PDF limits, Office limits, source roles, chunking, and course-scoped retrieval.
- Test progress transitions, interrupted jobs, token removal, note generation context, and unit chat context.
- Test free-time text, typed exam timetable, image timetable, unreadable images, invalid dates, unknown units, and correction before draft creation.
- Run backend tests with Moodle and Gemini mocked, then frontend lint and build. Perform a live check with a test Moodle site without logging tokens or private course content.
- Update project-context documentation with actual implementation and test evidence. Close the phase only after manual verification, owner understanding, and a clean commit.
