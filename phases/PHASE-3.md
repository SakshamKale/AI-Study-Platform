# Phase 3: React Frontend

## 1. Overview

Phase 3 connects the existing Spring Boot API to a responsive Next.js frontend.

This first frontend version implements only the features already available in the backend:

- Account registration
- Login with JWT authentication
- User-owned topic CRUD operations
- Logout

Future pages shown in the Stitch design, such as AI notes, document upload, quizzes, progress, and study planning, are intentionally not functional yet. They need backend support from later roadmap phases.

## 2. Technology

- Next.js 16
- React 19
- TypeScript
- Tailwind CSS (global styles and utility support)
- Spring Boot API on port `8080`
- use puppeter is future make the ui better to make codex to review it 



## 3. Screens and routes

| Route | Purpose |
|---|---|
| `/` | Redirects to login |
| `/register` | Creates an account using the backend registration endpoint |
| `/login` | Authenticates a user and starts a frontend session |
| `/topics` | Lists, creates, updates, and deletes the logged-in user’s topics |
| `/topics/[id]` | Retrieves and displays one topic |

## 4. API integration

The frontend API module is `frontend/lib/api.ts`.

| Frontend action | Backend endpoint | HTTP method |
|---|---|---|
| Register | `/api/auth/register` | POST |
| Login | `/api/auth/login` | POST |
| List topics | `/api/topics` | GET |
| Create topic | `/api/topics` | POST |
| Read one topic | `/api/topics/{id}` | GET |
| Update topic | `/api/topics/{id}` | PUT |
| Delete topic | `/api/topics/{id}` | DELETE |

The login response includes a JWT. The frontend adds it to every protected topic request:

```http
Authorization: Bearer <JWT_TOKEN>
```

## 5. Login and topic flow

```text
User enters email and password
        ↓
Next.js Login page
        ↓ POST /backend-api/auth/login
Next.js rewrite forwards request to Spring Boot /api/auth/login
        ↓
Spring Boot validates password and returns JWT
        ↓
Frontend saves JWT in sessionStorage
        ↓
User opens My Topics
        ↓ GET /backend-api/topics with Bearer JWT
Spring Security identifies the user from the JWT
        ↓
TopicService returns only that user's topics
        ↓
Frontend displays the topic list
```

## 6. Local development proxy

The browser runs Next.js on `http://localhost:3000`, while Spring Boot runs on `http://localhost:8080`.

`frontend/next.config.ts` rewrites:

```text
/backend-api/*  →  http://localhost:8080/api/*
```

This means the browser sends requests to the Next.js origin first. Next.js forwards them to Spring Boot, avoiding a local browser CORS issue without changing the current backend security configuration.

## 7. JWT storage decision

For this learning version, the JWT is stored in `sessionStorage`.

- The token is available while the browser tab remains open.
- Closing the tab removes the token.
- Logout explicitly removes the token.

This is a simple way to learn the Bearer-token request flow. It is not the final production security design. A later production-security improvement should use secure HttpOnly cookies and CSRF protection.

## 8. User experience and responsive design

The interface uses the local Stitch design reference as inspiration:

- Warm off-white study canvas
- Calm blue primary actions
- Simple card layout with readable spacing
- Login and registration screens for wide and narrow screens
- A desktop topic workspace that becomes one column on mobile
- Loading, empty, validation, and backend-error states

## 9. Verification

The frontend project passed:

```text
npm run lint   — passed
npm run build  — passed
```

Manual browser testing was completed by the project owner for:

- Registration
- Login
- Topic creation
- Topic viewing
- Topic editing
- Topic deletion
- Logout

## 10. Run locally

Start the backend from the repository root:

```powershell
.\mvnw.cmd spring-boot:run
```

In a second terminal, start the frontend:

```powershell
cd frontend
npm run dev
```

Open `http://localhost:3000`.

## 11. Phase status

The current Phase 3 scope is implemented, built, linted, manually tested, and documented. Later frontend work should extend this foundation only when the corresponding backend roadmap phase is implemented.
