# Phase 6: Quizzes, Flashcards, and Score History

## Goal

Help a learner check and review what they studied. Quizzes are scored by the
backend and retain attempts. Flashcards will be reviewed and retain review
history. Phase 6 stays in the existing modular monolith and uses the current
JWT ownership model.

## Slice status

| Slice | Scope | Status |
|---|---|---|
| 1 | Manual quizzes, server scoring, attempt history, topic-delete cleanup | Implemented; targeted tests pass |
| 2 | Gemini quiz generation and validation | Implemented; focused and full backend tests pass |
| 3 | Manual topic-level flashcards and review history | Implemented; focused tests pass |
| 4 | AI flashcard generation | Planned |
| 5 | Topic page UI and phase documentation/browser verification | Planned |

## Slice 1: Manual quizzes

### Endpoints

All endpoints require the existing JWT. Missing and non-owned topics or quizzes
return `404`.

| Method | Path | Behavior |
|---|---|---|
| POST | `/api/topics/{topicId}/quizzes` | Create a manual quiz (`201 Created`) |
| GET | `/api/topics/{topicId}/quizzes` | List quiz summaries: attempt count and latest score/date |
| GET | `/api/quizzes/{quizId}` | Return the take view: prompts and options, without correct answers or explanations |
| PUT | `/api/quizzes/{quizId}` | Replace a quiz before its first attempt; returns `409 Conflict` after an attempt |
| DELETE | `/api/quizzes/{quizId}` | Delete the quiz, questions, attempts, and answers (`204 No Content`) |
| POST | `/api/quizzes/{quizId}/attempts` | Score a complete submission on the server and return per-question results |
| GET | `/api/quizzes/{quizId}/attempts` | Return the authenticated owner's attempt history, newest first |

A quiz has 5–10 questions. Each has a prompt, four options, one correct option
index, and an optional explanation. Attempts require one answer for every quiz
question exactly once. The backend calculates the score using the stored
correct option indexes; a client cannot submit its own score. Correct indexes
and explanations are omitted from the take view and returned after submission.
Attempts are insert-only. A quiz is locked against edits after the first
attempt so previous results keep referring to the same questions.

### Data and deletion

`quizzes` belongs to a topic and owner. `quiz_questions` stores ordered
questions and options as JSON text. `quiz_attempts` stores score totals and
submission time. `quiz_attempt_answers` stores each selected option and
whether it was correct. Topic deletion removes answers, attempts, questions,
and quizzes in foreign-key order inside the existing topic-delete transaction,
then removes notes and the topic.

### Request flow

```text
Browser sends quiz + JWT
  -> QuizController validates the request
  -> QuizService finds the topic owned by the JWT user
  -> QuizService saves quiz and questions
  -> PostgreSQL returns generated IDs

Browser submits question IDs and selected option indexes + JWT
  -> QuizService finds the owned quiz and its stored questions
  -> Service requires one valid answer per question and scores them
  -> Service saves attempt and answer rows in one transaction
  -> Response returns score, correct indexes, and explanations
```

### Verification

The targeted Maven command on 2026-12-23 passed **36 tests** with 0 failures,
0 errors, and 0 skipped. The full backend suite then passed **123 tests** with
0 failures, 0 errors, and 0 skipped:

```powershell
.\mvnw.cmd '-Dtest=QuizServiceTest,TopicServiceTest,GlobalExceptionHandlerTest,QuizFlowIntegrationTest' test
```

Both runs used JDK 23 and local PostgreSQL. Coverage includes backend service
behavior, API validation/error mappings, authenticated owner isolation,
score/history responses, edit locking, and topic-delete cleanup.

## Slice 2: AI quiz generation

### Endpoint

| Method | Path | Behavior |
|---|---|---|
| POST | `/api/topics/{topicId}/quizzes/generate` | Generate and save an owner-scoped AI quiz (`201 Created`) |

The backend first checks topic ownership. It uses the topic's newest saved note
as additional study context when one exists; with no note it generates from the
subject and topic alone. Gemini must return a validated title and 5–10
multiple-choice questions. Each question has four distinct nonblank options,
one correct option index from 0 to 3, and an optional explanation. Invalid or
incomplete model output is rejected before persistence. Provider errors use the
existing `502`, `503`, and `504` handling.

The quiz has `source=AI` and keeps a nullable `source_note_id` reference to the
note used as its context. Deleting that note clears the reference and keeps the
quiz and questions. This avoids deleting learning material just because its
source note was removed.

### Request flow and transaction choice

```text
POST /api/topics/{topicId}/quizzes/generate + JWT
  -> QuizGenerationService checks topic ownership and reads newest owned note
  -> GeminiQuizGenerator calls Gemini outside a database transaction
  -> GeneratedQuizPayload is parsed and Bean-validated
  -> QuizService opens a short transaction and rechecks owned topic/source note
  -> quiz and ordered questions are saved together
  -> 201 response returns the quiz take view (without answer key/explanations)
```

If Gemini fails or returns invalid data, `QuizService` is never called and no
quiz rows are saved. The external network wait therefore does not hold a
database transaction open.

### Verification

On 2026-12-23, the focused suite passed **29 tests** and the complete backend
suite passed **132 tests**, each with 0 failures, 0 errors, and 0 skipped. The
full run used JDK 23 and local PostgreSQL. Coverage includes the Gemini
structured-output adapter, topic-only fallback, newest-note context, owner
isolation before model invocation, no-save-on-AI-failure, persistence of an AI
quiz, and keeping a generated quiz after its source note is deleted.

## Slice 3: Manual flashcards and review history

### Endpoints

All endpoints require the existing JWT. Card and topic lookups are scoped to
the authenticated owner; missing or non-owned resources return `404`.

| Method | Path | Behavior |
|---|---|---|
| POST | `/api/topics/{topicId}/flashcards` | Create a manual flashcard (`201 Created`) |
| GET | `/api/topics/{topicId}/flashcards` | List the owner's cards for a topic, newest first |
| GET | `/api/flashcards/{flashcardId}` | Get one owned flashcard |
| PUT | `/api/flashcards/{flashcardId}` | Edit its front and back; existing review rows stay intact |
| DELETE | `/api/flashcards/{flashcardId}` | Delete its reviews and then the card (`204 No Content`) |
| POST | `/api/flashcards/{flashcardId}/reviews` | Append an `AGAIN`, `HARD`, `GOOD`, or `EASY` review (`201 Created`) |
| GET | `/api/flashcards/{flashcardId}/reviews` | Return the owner's review history, newest first |

Cards are stored in `flashcards` with their topic and user. Each review is a
separate append-only row in `flashcard_reviews`, linked to both card and user,
with its rating and timestamp. Editing a card changes its current text but
does not rewrite its review history. Deleting a card removes its reviews
first. Deleting a topic removes all its review rows and cards before the
existing quiz, note, and topic cleanup completes in the topic transaction.

### Request flow

```text
Browser sends card/review request + JWT
  -> FlashcardController validates the request DTO
  -> FlashcardService reads the authenticated email
  -> owned topic/card lookup verifies access
  -> FlashcardRepository or FlashcardReviewRepository accesses PostgreSQL
  -> DTO response returns card data or rating history
```

### Verification

On 2026-12-24, the focused command below passed **37 tests** and the full
backend suite passed **141 tests**, each with 0 failures, 0 errors, and 0
skipped. Both runs used JDK 23 and local PostgreSQL. The integration
test exercised card create/list/edit, two ratings and retained history,
cross-user `404` responses, direct card deletion, and topic deletion cleanup.

```powershell
.\mvnw.cmd '-Dtest=FlashcardServiceTest,FlashcardFlowIntegrationTest,TopicServiceTest,GlobalExceptionHandlerTest' test
```

## Remaining Phase 6 work

AI flashcard generation, topic-page UI, and browser verification remain. The
next planned task is Slice 4 (AI flashcard generation). Phase 6 is not complete
until all slices, relevant browser checks, and documentation are finished.
