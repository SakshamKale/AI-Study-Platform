# Render free deploy prep

This repository contains files for a basic free Render deploy. The app is not live until the services below are created in the Render Dashboard. Creating those services is a manual step. This document does not create them.

## Local run

Local defaults stay the same:

- Backend: `http://localhost:8080`
- Frontend: `http://localhost:3000`
- Database: `jdbc:postgresql://localhost:5432/ai_study_platform`
- Frontend rewrite: `/backend-api/*` goes to `BACKEND_API_ORIGIN`, which defaults to `http://localhost:8080`

Keep using the existing local environment variables `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, and `GEMINI_API_KEY`. `XAI_API_KEY` is optional and is used only when Gemini is rate limited or unavailable.

## Services to create on Render

Create these three free resources, in the same region:

1. **PostgreSQL** named `ai-study-platform-db`, plan Free, database `ai_study_platform`, PostgreSQL 18. After it is available, enable pgvector with `CREATE EXTENSION vector;` if the backend has not already done that on startup.
2. **Web service** named `ai-study-platform-api`: Docker, plan Free, Dockerfile at the repo root, health check path `/api/health`.
3. **Web service** named `ai-study-platform-web`: Node, plan Free, root directory `frontend`, build `npm ci && npm run build`, start `npm start`.

`render.yaml` is a Blueprint that describes the same three resources. Applying a Blueprint in the Render Dashboard is optional. Either path still requires a Render account action. Free web services spin down after 15 idle minutes. Free Postgres expires after 30 days, has 1 GB storage, and has no backups.

Free web services cannot receive private network traffic, so the frontend must call the backend public HTTPS URL.

## Environment variable names

Do not commit secret values. Enter them only in the local environment or the Render Dashboard.

### Backend

| Name | Purpose |
|---|---|
| `DB_URL` | Database URL. Local default is `jdbc:postgresql://localhost:5432/ai_study_platform`. Render Postgres supplies `postgresql://...`; the backend converts that to JDBC and adds `sslmode=require` for non-local hosts. |
| `DATABASE_URL` | Same role as `DB_URL`. Used when `DB_URL` is unset. |
| `DB_USERNAME` | Database user. |
| `DB_PASSWORD` | Database password. |
| `JWT_SECRET` | Base64-encoded JWT signing secret. |
| `GEMINI_API_KEY` | Gemini API key. Gemini stays the first provider. |
| `XAI_API_KEY` | Optional xAI Grok API key. Used only when Gemini returns a rate limit or unavailable response. |
| `PORT` | HTTP port. Local default `8080`. Render sets this automatically. |

### Frontend

| Name | Purpose |
|---|---|
| `BACKEND_API_ORIGIN` | Public backend origin used by the Next.js rewrite. Local default `http://localhost:8080`. On Render this should be the backend `RENDER_EXTERNAL_URL`. |
| `NODE_VERSION` | Node.js version for the frontend service. |
| `PORT` | Set by Render for the Next.js process. |

## Secrets to enter in Render

If the services are created by hand, enter:

- `GEMINI_API_KEY`
- `XAI_API_KEY` if Grok fallback should be available
- `JWT_SECRET` as a Base64 value
- `DB_USERNAME` and `DB_PASSWORD` from the Render Postgres instance
- `DB_URL` or `DATABASE_URL` from the Render Postgres connection string
- `BACKEND_API_ORIGIN` as the backend public HTTPS URL

If the Blueprint is applied, Render can fill the database values and generate `JWT_SECRET`. `GEMINI_API_KEY` still has to be entered because it is marked `sync: false`. Enter `XAI_API_KEY` as well if Grok fallback should be available.
