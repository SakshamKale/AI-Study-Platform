# AI Study Platform Project Context

## Purpose

AI Study Platform is a learning-focused product and engineering project. Its goal is to help a user organise study material today, then progressively add reliable AI-assisted study workflows. The project is also a portfolio and learning vehicle for backend engineering, AI application engineering, security, testing, system design, and production operations.

The project must be built for understanding, not for generating large amounts of code quickly. Each phase should produce code that the project owner can explain, test, document, and commit.

## Product direction

The current product lets authenticated users create and manage private study topics, generate structured AI notes, and upload PDFs for validated, page-aware text extraction. The official roadmap plans the following product capabilities, but they are not implemented unless explicitly stated in `CURRENT_STATUS.md`:

- Structured AI-generated notes (implemented in Phase 4)
- Syllabus and PDF processing (Phase 5 completed: upload validation, page-aware extraction, bounded Gemini Vision OCR fallback for scanned/low-text PDF pages, persistence, syllabus-level Gemini topic suggestions, human review, explicit PDF safety limits, and retry after Gemini suggestion failure)
- Quizzes and flashcards (Phase 6 implements manual and AI quiz/flashcard workflows, backend scoring and review history, and a topic-page tab UI; manual browser verification remains pending)
- Grounded chat across a user's saved PDFs with citations (Phase 7 implementation is present; live browser verification is pending)
- A bounded study coach that reads the user's saved topics, saved syllabus pages, and quiz attempt history, drafts an exam schedule from the user's weekly availability, and waits for review before saving (Phase 8 implementation is present; manual browser verification and a clean commit remain)
- Moodle import and natural-language planner input are implemented in Phase 9 (`phases/PHASE-9.md`): courses become subjects, syllabus units become topics, Moodle sections organize resources, and voice input is deferred. After Phase 9, the learner chooses which Moodle courses to import. Syllabus headings such as units or practical numbers become topics even when a course has no teacher notes. Automatic unit notes run only when teacher notes were imported. Calendar connection is not implemented.

The long-term goal is a reliable, measurable, production-ready AI study platform, not merely a chatbot connected to an API.

## Current phase

Phase 4 (AI Notes Generation) is complete, including testing, as confirmed by the project owner. Phase 5 PDF processing and topic suggestions are implemented; retry-after-refresh browser verification and a clean commit remain. Phase 6 quiz and flashcard features are implemented; manual browser verification and a clean commit remain. Phase 7 RAG implementation is present: PDF text is chunked, embeddings are stored in pgvector, and authenticated chat searches all of the current user's saved PDFs and returns verified file/page citations. On 2026-12-25, all 167 backend tests and frontend lint/build passed. A live browser/Gemini smoke test and a clean commit remain before Phase 7 meets the project's completion criteria. Phase 8's backend context, Gemini draft, explicit save/read/delete APIs, and `/study-plan` UI are implemented. On 2026-12-26, the full backend suite passed 196 tests and frontend lint/build passed. Manual browser verification and a clean commit remain before Phase 8 is closed.

Phase 9 follows the eight slices in `phases/PHASE-9.md`. Slices 1 through 8 are merged. Slice 8 extracts planning details from typed free-time text and either a typed exam timetable or one JPEG/PNG timetable image, lets the learner correct those details, and then continues through the Slice 7 unsaved draft planner. Later Moodle changes let the learner choose which courses to import, create topics from the syllabus when a course has no teacher notes, skip automatic unit notes unless teacher notes were imported, read practical-number or other numbered syllabus headings as topics, create one topic per practical even when those headings share one extracted line, hide per-file Moodle import failures on the finished import screen, and open a study workspace after Moodle import. The workspace keeps a dark left course list, unit chat in the center, and a right Study context panel. Create plan, Quiz, and Flashcards sit in that right panel with the unit headings. Wrapped syllabus lines are rejoined so the right panel shows each unit heading in full. The chat composer stays at the bottom of the center column, with a plus control for unit PDF upload. Unit chat uses saved syllabus and notes as context and Gemini generates the reply (Grok if Gemini fails). Asking to summarize the unit generates full notes. `/study` can delete a chat or an imported subject after confirmation, and asking the chat to create notes saves notes for the selected unit. `/study-plan` asks for hours per day and the exam date, optionally accepts a timetable image or file, creates the plan directly, and shows the plan text. Render free-deploy files and configurable database and frontend API origins are merged. Generated AI note placement is still undecided. Phase 10 has not started.

## Engineering principles

- Use a modular monolith: one Spring Boot backend with logical modules as the product grows.
- Keep business rules and authorization in backend code. Never trust an LLM to enforce access control.
- Scope every user-owned database query to the authenticated user.
- Add infrastructure only when the roadmap calls for it and a measured need justifies it.
- Prefer PostgreSQL and pgvector initially; do not introduce a dedicated vector database, microservices, Kubernetes, Redis, or queues prematurely.
- Treat AI output and uploaded content as untrusted until validated.
- Measure reliability, quality, latency, and cost before optimising.

## Current technology stack

| Area | Current technology |
|---|---|
| Backend | Java 21, Spring Boot 4.1.2, Maven |
| Data | PostgreSQL, Spring Data JPA, Hibernate |
| Vector search | PostgreSQL pgvector extension; Gemini `gemini-embedding-2` vectors at 768 dimensions |
| Backend security | Spring Security, BCrypt, JJWT |
| PDF processing | Apache PDFBox 3.0.8 (validation and page-aware text extraction) |
| Frontend | Next.js 16, React 19, TypeScript, Tailwind CSS |
| Testing | JUnit 5, Mockito, Spring Boot integration testing, MockMvc |
| Local development | Spring Boot on port 8080; Next.js on port 3000 |
| Deploy prep | Render Blueprint, backend Dockerfile, configurable `DB_URL` / `DATABASE_URL` and `BACKEND_API_ORIGIN`. The app is not deployed. |

## Sources of truth

Read these before making project decisions:

1. `../AI Study Platform Updated Roadmap (Product, AI Reliability, Scale) (1).docx` for the full 20-phase roadmap and guiding principles.
2. `phases/PHASE-1.md` onward for phase scope and implementation records, including the planned `phases/PHASE-9.md`.
3. This `project-context/` folder for the current factual summary.
4. The source code when documentation and code disagree.

## Known missing product information

The repository does not currently define target user personas, a business model, a privacy policy, a public deployment target, or success metrics. Do not invent these details; record a decision when they are defined.
