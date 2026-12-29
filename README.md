# AI Study Platform

AI Study Platform is a private study app. A signed-in learner can organise subjects and topics, import chosen Moodle courses, study a unit in a three-column workspace, take quizzes and flashcards, and create a study plan for an exam.

This repository is a modular monolith: one Spring Boot API and one Next.js frontend. It is also a learning project, so the docs in `project-context/` describe what is implemented and what is still pending.

## What the app does

After login, the site opens Moodle import. The learner can also work from the Subjects pages, upload a syllabus PDF, generate notes, and chat with saved PDFs.

Each account sees only its own topics, notes, quizzes, flashcards, PDFs, Moodle courses, and study plans. The backend checks ownership. The frontend does not enforce those rules.

## Stack

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4.1.2, Spring Security, Spring Data JPA |
| Frontend | Next.js 16.4.6, React 19, TypeScript |
| Database | PostgreSQL with the pgvector extension |
| AI | Google Gemini (`gemini-3.5-flash-lite` for generation, `gemini-embedding-2` for 768-dimension embeddings) |
| Auth | Registration and login, BCrypt password hashes, JWT stored in browser `sessionStorage` |

The frontend calls the backend through the Next.js rewrite `/backend-api/*`. Locally that rewrite points at `http://localhost:8080`.

## Main features

- **Accounts.** Register and log in. The JWT stays in the current browser tab.
- **Subjects and topics.** Group topics by subject, rename a subject, mark a topic important, and open a topic page with Notes, Quizzes, and Flashcards tabs.
- **Notes.** Create, edit, and delete structured notes, or generate notes with Gemini.
- **Syllabus PDFs.** Upload a PDF, extract page text, review Gemini topic suggestions, and approve topics. If suggestion generation fails after upload, retry from the saved document without uploading again.
- **Moodle import.** Check a public HTTPS Moodle site, choose which courses to import, and import only those courses. Syllabus headings such as units or practical numbers become topics even when a course has no teacher notes. The Moodle token is used for the running import and is not saved.
- **Study workspace.** `/study` shows imported courses on the left, unit chat in the center, and Study context on the right. Create plan, Quiz, and Flashcards sit in that right panel with the unit headings.
- **Unit chat.** Ask about the selected unit. Saved syllabus, study notes, and PDFs are context; Gemini generates the reply (Grok if Gemini fails). Summarize the unit to get full notes. Asking the chat to create notes saves notes for that unit. Upload a unit PDF from the plus control on the composer.
- **Quizzes.** Create a quiz by hand or with Gemini, take it, and see backend-scored results and attempt history.
- **Flashcards.** Create cards by hand or with Gemini, reveal the answer, rate a review, and see review history.
- **Study plan.** `/study-plan` asks for hours per day and the exam date, and optionally a timetable image or file. The page creates and saves the plan, then shows the plan as text. Saved plans can be listed and deleted. This page does not connect to a calendar.
- **PDF chat.** `/chat` answers questions across the learner's saved PDFs and shows cited filenames and pages. Leaving or refreshing the page clears that conversation.

Voice input and calendar connection are not implemented. Phase 10 has not started.

## Local setup

### Prerequisites

- Java 21
- Node.js 20 or later. The Render frontend service uses Node 22.
- PostgreSQL with pgvector installed
- A Gemini API key for note generation, quiz and flashcard generation, embeddings, unit chat, PDF chat, and study-plan creation

### PostgreSQL

Create a database named `ai_study_platform`. The backend default URL is:

```text
jdbc:postgresql://localhost:5432/ai_study_platform
```

pgvector must be installed on the PostgreSQL server. On startup the backend runs `CREATE EXTENSION IF NOT EXISTS vector`. If that fails and the extension is still missing, run this in the database:

```sql
CREATE EXTENSION vector;
```

Hibernate creates and updates tables on startup (`ddl-auto=update`). There is no separate migration tool.

### Environment variables

The backend reads process environment variables. It does not load a `.env` file by itself. `.env.example` lists the names only. Copy those names into your local environment. Do not commit secret values.

| Name | Purpose |
|---|---|
| `DB_USERNAME` | PostgreSQL user |
| `DB_PASSWORD` | PostgreSQL password |
| `JWT_SECRET` | Base64-encoded JWT signing secret |
| `GEMINI_API_KEY` | Gemini API key |
| `XAI_API_KEY` | Optional xAI Grok key used only when Gemini is rate limited or unavailable |
| `DB_URL` | Optional JDBC or Postgres URL. Defaults to `jdbc:postgresql://localhost:5432/ai_study_platform` |
| `DATABASE_URL` | Optional. Used when `DB_URL` is unset |
| `PORT` | Optional backend port. Defaults to `8080` |
| `BACKEND_API_ORIGIN` | Optional frontend rewrite origin. Defaults to `http://localhost:8080` |

`JWT_SECRET` must be Base64. One way to make a local value is `openssl rand -base64 32`. Keep the real value out of git.

On Windows PowerShell, set a variable for the current session with `$env:DB_USERNAME = "your-local-user"`. On macOS or Linux, use `export DB_USERNAME=your-local-user`.

### Backend

From the repository root:

```bash
./mvnw spring-boot:run
```

On Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

The API listens on `http://localhost:8080`. `GET /api/health` is public and returns `{"status":"ok"}` when the backend is up.

Backend tests:

```bash
./mvnw test
```

On Windows, use `.\mvnw.cmd test`. The tests expect local PostgreSQL and the same database environment variables.

### Frontend

In a second terminal:

```bash
cd frontend
npm install
npm run dev
```

Open [http://localhost:3000](http://localhost:3000). Register an account, then log in.

Frontend checks:

```bash
npm run lint
npm run build
```

There is no automated frontend test suite yet.

## Repository layout

| Path | Role |
|---|---|
| `src/main/java/com/saksham/Aistudyplatform/` | Spring Boot API |
| `src/main/resources/application.properties` | Backend configuration from environment variables |
| `frontend/` | Next.js app |
| `project-context/` | Current status, architecture, and decisions |
| `phases/` | Phase notes |
| `DEPLOY.md` | Prepared Render free-deploy steps |
| `.env.example` | Environment variable names, with no secret values |

## Deploy

See [DEPLOY.md](DEPLOY.md) for the prepared free Render files. Those files do not create services by themselves. The app is not live until the PostgreSQL database, backend web service, and frontend web service are created in the Render Dashboard.
