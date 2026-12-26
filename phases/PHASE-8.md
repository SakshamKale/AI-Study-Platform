# Phase 8: Bounded Study Coach

## Goal

Help a learner turn their saved study material, exam date, and weekly availability into a practical schedule. The coach proposes a draft; the learner reviews it and explicitly chooses whether to save it.

This is a bounded AI workflow inside the existing Spring Boot modular monolith. It is not an autonomous tool-using agent: Gemini makes one structured generation request, and backend code validates the result. It cannot write data or call external services on its own.

## Implemented scope

- Read the authenticated user's topic names and importance flags, saved syllabus page text, and quiz attempt score summaries.
- Accept a future exam date and one or more weekly day/time availability windows.
- Ask Gemini for a plan of up to 60 sessions, using supplied topics and availability, ending before the exam.
- Validate the generated output in backend code: sessions refer to owned topics, occur between tomorrow and the day before the exam, fit a matching weekly availability window, have valid start/end times, and do not overlap.
- Return the plan as an unsaved draft. Gemini generation itself does not save a plan.
- Let the user edit draft session dates, times, topic labels, and goals, remove unwanted sessions, and explicitly save the reviewed draft.
- Persist and list saved plans; read or delete an individual plan with owner checks.
- Keep external calendar and Moodle actions out of this phase.

## Slice status

| Slice | Scope | Status |
|---|---|---|
| 1 | Study plan and session persistence model, validation bounds, and repository | Implemented |
| 2 | Load owner-scoped topics, syllabus pages, and quiz attempt context | Implemented |
| 3 | Gemini structured plan draft, prompt boundaries, output validation, and error handling | Implemented |
| 4 | Explicit plan save, list, get, delete APIs and ownership validation | Implemented |
| 5 | Responsive `/study-plan` UI for availability input, draft review/edit, explicit save, and saved plan management | Implemented; automated checks pass |

## API

All endpoints require a Bearer JWT. The backend gets the owner email from the Spring Security authentication context.

### Generate an unsaved draft

`POST /api/study-plans/draft` returns `200 OK`.

```json
{
  "examDate": "2027-02-20",
  "weeklyAvailability": [
    { "dayOfWeek": "MONDAY", "startTime": "17:00:00", "endTime": "19:00:00" },
    { "dayOfWeek": "WEDNESDAY", "startTime": "18:00:00", "endTime": "20:00:00" }
  ]
}
```

Response:

```json
{
  "examDate": "2027-02-20",
  "sessions": [
    {
      "studyDate": "2027-02-03",
      "startTime": "17:00:00",
      "endTime": "18:00:00",
      "topicName": "Java — Collections",
      "goal": "Review maps and sets, then answer practice questions"
    }
  ]
}
```

The actual session list depends on user data, exam date, and availability. It is returned for review and is not stored by this endpoint.

### Save the reviewed plan

`POST /api/study-plans` returns `201 Created`. The browser sends the reviewed `examDate` and `sessions` from the draft; availability is not persisted.

```json
{
  "examDate": "2027-02-20",
  "sessions": [
    {
      "studyDate": "2027-02-03",
      "startTime": "17:00:00",
      "endTime": "18:00:00",
      "topicName": "Java — Collections",
      "goal": "Review maps and sets"
    }
  ]
}
```

Other routes:

| Method | Path | Result |
|---|---|---|
| GET | `/api/study-plans` | Current user's saved plans and sessions |
| GET | `/api/study-plans/{id}` | One owned plan; missing or non-owned plan is `404` |
| DELETE | `/api/study-plans/{id}` | Delete an owned plan and child sessions; `204 No Content` |

There is no update endpoint. Users edit the generated draft before saving. They can delete a saved plan and create a replacement.

## Request flow

```text
Learner enters exam date and weekly availability
  -> browser sends JWT + request to POST /api/study-plans/draft
  -> StudyContextService reads this user's topics, syllabus pages, and quiz attempt summaries
  -> GeminiStudyPlanGenerator asks Gemini for structured sessions
  -> backend validates dates, topic membership, available times, and overlap
  -> browser displays draft and lets learner adjust dates/times/topic labels/goals or remove sessions
  -> learner presses Save reviewed plan
  -> POST /api/study-plans -> StudyPlanService transaction saves parent and sessions
  -> saved plans reload from GET /api/study-plans after a refresh
```

The model receives the planning request and study context as data, inside prompt delimiters. The prompt says to treat those values as data, use only supplied topics and availability, and prioritize important topics and weaker quiz results. Backend checks remain authoritative even if Gemini ignores these instructions.

## Database

```text
app_users 1 ─── * study_plans 1 ─── * study_plan_sessions
```

- `study_plans`: generated identity, owner, exam date, and creation timestamp.
- `study_plan_sessions`: parent plan, study date, start/end time, topic label, and goal.
- Saving the plan and sessions occurs in a transaction.
- JPA cascade/orphan removal deletes sessions with their parent plan.
- The existing PostgreSQL database and Hibernate schema update are used; no external database or migration dependency was added.

## Frontend

The responsive `/study-plan` workspace asks for the exam date and recurring weekly availability. The user can edit the dates, times, topic labels, and goals in the generated draft, remove unwanted sessions, and then choose **Save reviewed plan**. Saved plans are fetched again from the backend when the page is opened, so they remain visible after refresh. The page can delete a saved plan. It does not connect a calendar or Moodle.

## Security and reliability

- Every saved-plan read and delete is scoped by both plan ID and authenticated owner email.
- Draft context queries are owner-scoped. The model is not asked to make authorization decisions.
- Draft validation rejects unknown topic names, dates outside the requested range, times outside weekly availability, invalid time ranges, and overlapping sessions.
- Save validation rejects invalid future exam/session dates, invalid time ranges, empty or oversized session lists, and overlaps.
- Draft and saved-plan endpoints return safe errors for invalid plans and missing/non-owned plans.
- Gemini failures are mapped through the existing AI error handling. No plan is saved when draft generation fails.
- Study data sent to Gemini includes syllabus page text and quiz scores. Users should understand that those details are sent to the configured Gemini API when requesting a draft.

## Not included

- Moodle authorization or automatic course/topic import.
- Google/Outlook calendar connection, event creation, or calendar permissions.
- ICS or PDF timetable import.
- Automatic plan changes, reminders, or background agent actions.
- Persistent editing of a saved plan; the API currently supports list/read/delete after save.
- Live Gemini quality or latency evaluation dataset.

## Verification

On 2026-12-26, using JDK 23 and the configured local PostgreSQL database:

- `.\mvnw.cmd test`: **196 tests**, 0 failures, 0 errors, and 0 skipped; `BUILD SUCCESS`.
- `StudyPlanFlowIntegrationTest` used the real Spring Security filter chain and PostgreSQL to check save/list/read/delete and cross-user `404` behavior. Gemini was not called in this test.
- In `frontend/`, `npm run lint`: passed.
- In `frontend/`, `npm run build`: passed and included `/study-plan`.

Manual browser verification with a live Gemini request remains pending. Automated tests do not measure schedule quality or live provider latency. Phase 8 should be closed only after owner review and a clean Git commit, following the repository's quality rule.
