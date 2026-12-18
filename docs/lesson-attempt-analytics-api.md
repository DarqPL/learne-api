# Quiz Attempt Timing and Teacher Lesson Analytics API

Covers server-tracked lesson-quiz timing, teacher lesson attempt analytics, and how the
student result-review gate interacts with these endpoints.

## 1. Student quiz start/resume

`POST /api/student/enrollments/{enrollmentId}/lessons/{lessonId}/quiz/start` (role `STUDENT`)

- Enforces the same checks as `GET .../quiz`: enrollment ownership, course access, approved
  course/lesson (excludes placement), and lesson progress not `LOCKED`. The existing
  `GET .../quiz` endpoint stays read-only and does not create or resume a session.
- Response `200 OK`:

```json
{
  "quiz": { "...": "existing StudentQuizResponse" },
  "attemptSession": {
    "id": 777,
    "startedAt": "2026-12-18T08:30:00Z",
    "expiresAt": "2026-12-18T10:30:00Z"
  }
}
```

- The transaction locks the student's `lesson_progress` row for `enrollmentId + lessonId`
  (`PESSIMISTIC_WRITE`) before looking up/creating a session, so concurrent starts (multiple tabs,
  React StrictMode double effects, parallel calls) serialize to one active session and never reset
  `startedAt`.
- Session TTL is **2 hours**: new sessions use `startedAt = now`, `expiresAt = now + 2h`.
  Resuming returns the earliest active unsubmitted session ordered by `(startedAt ASC, id ASC)`
  without extending `expiresAt`; extra active sessions for the key are deleted.
- When no active session exists, start creates a new one and deletes expired unsubmitted sessions
  whose `expiresAt <= now - 24h` (**24-hour grace cleanup**). Recently expired unsubmitted rows
  stay available for late submission. Cleanup is opportunistic per user/enrollment/lesson; there
  is no scheduled cleanup job.
- Start has no attempt/progress/stats side effects: no `quiz_attempts`, no `lesson_progress`
  status/`startedAt` change, and no XP/activity/stats change.
- Errors follow existing student learning semantics: `404 Enrollment not found.` (missing/not
  owned), `403 Course access is required.`, `404 Lesson not found.` (missing, unapproved, or
  placement), `400 Lesson is locked.`; security also returns 401/403 for bad tokens or non-student
  roles.

## 2. Student quiz submit

`POST /api/student/enrollments/{enrollmentId}/lessons/{lessonId}/quiz/submit` (role `STUDENT`)

```json
{
  "attemptSessionId": 777,
  "answers": [
    { "questionId": 42, "selectedOptionId": 11 }
  ]
}
```

- `attemptSessionId` is **required** and must be a positive Long: missing, `0`, or negative fails
  validation with `400`. There is no sessionless submit path for new attempts.
- Enrollment/access/lesson approved/locked validation keeps the existing order and errors. Submit
  locks the `lesson_progress` row for `enrollmentId + lessonId` first and then locks the student's
  session row (`PESSIMISTIC_WRITE`), matching start's progress -> session lock order to serialize
  start/submit per enrollment + lesson and close deadlock/race edges.
- Session errors:
  - Missing session, another student's session, or a session tied to another enrollment/lesson:
    `404 Quiz session not found.`
  - Session already linked to a submitted attempt: `409 Quiz session has already been submitted.`
- Duration is calculated on the server from the session's `startedAt` to one captured
  `submittedAt`: `durationSeconds = min(7200, max(0, elapsedSeconds))`. Client-supplied duration
  is not accepted or read. Historical attempts created before this feature keep
  `duration_seconds = NULL`.
- Expired but unsubmitted sessions remain submittable (even if a newer start created another
  session); the recorded duration is capped at 7200 seconds. On success the session's
  `submitted_attempt_id` links to the new attempt and other unsubmitted sessions for the same
  user/enrollment/lesson are deleted in the same transaction.
- Concurrent duplicate submits for the same session are serialized: exactly one succeeds and
  creates one attempt; the other returns `409`. Any validation/transaction failure rolls back
  without linking or deleting sessions.
- Response remains `SubmitQuizResponse` (attempt id, score/pass, review-gate metadata, progress,
  stats, answers); session internals are not exposed.
- Other errors: `400 Lesson is locked.` or answer validation errors; `404 Lesson not found.`
  (absent/unapproved/placement progress row); `403 Course access is required.`

## 3. Teacher lesson attempt list

`GET /api/teacher/courses/{courseId}/lessons/{lessonId}/attempts` (role `TEACHER`)

- Course must be owned by the authenticated teacher; otherwise `404 Course not found.` Both
  teacher analytics endpoints require the `TEACHER` role (401/403 via security layer).
- Lesson resolution uses explicit `revisionId`:
  - No `revisionId`: `lessonId` is a live `Lesson` in the course and must not be a placement test.
  - `revisionId` present: `lessonId` is a `LessonRevision` in that revision's topics; placement
    lessons are rejected. The revision must belong to the course and teacher. If the lesson
    revision has a `sourceLesson`, analytics resolve that live lesson ID; if `sourceLesson` is
    null (revision-only lesson), return an empty page with `lessonId: null`. Stale/mismatched
    namespace IDs and placement representations return `404 Lesson not found.` rather than being
    reinterpreted in another ID namespace.
- Query parameters and normalization:

| Parameter | Behavior |
| --- | --- |
| `revisionId` | Optional explicit revision namespace; positive Long resolved as above |
| `q` | Trimmed, truncated to 100 chars, case-insensitive literal substring of student full name or email; `!`, `%`, `_` escaped; blank = no search |
| `from` / `to` | Optional ISO `yyyy-MM-dd`; inclusive calendar days in `Asia/Ho_Chi_Minh` (`from` start inclusive, `to` as exclusive start of next day); malformed -> `400`; `from > to` -> `400 Invalid date range.` |
| `result` | Optional `ALL` (default) / `PASSED` / `FAILED`; trimmed and case-insensitive; blank means all; other -> `400 Invalid result filter.` |
| `page` | Default `0`; negative clamps to `0` |
| `size` | Default `20`; clamps to `1..100` |

- Filters apply to individual attempts. Only students with at least one matching attempt appear;
  attempt counts, best/latest score, latest pass flag, and totals reflect matching attempts only.
- Students are ordered by latest matching attempt `submittedAt DESC`, then student ID ascending.
  Attempts inside a student group are newest first (`submittedAt DESC`, `id DESC`).
  `attemptNumber` is the overall 1-based chronological attempt number for that student + live
  lesson across all submitted attempts, not truncated by filters.
- Abandoned/unsubmitted sessions never appear. Historical attempts have `durationSeconds: null`.
  The list endpoint never includes per-question answers.
- Grouped response example:

```json
{
  "lessonId": 200,
  "totalAttempts": 31,
  "page": 0,
  "size": 20,
  "totalElements": 12,
  "totalPages": 1,
  "content": [
    {
      "studentId": 5,
      "fullName": "Nguyen Van A",
      "email": "a@example.com",
      "attemptCount": 3,
      "bestScorePercent": 80,
      "latestScorePercent": 40,
      "latestPassed": false,
      "latestSubmittedAt": "2026-12-18T08:30:00Z",
      "attempts": [
        {
          "attemptId": 101,
          "attemptNumber": 3,
          "submittedAt": "2026-12-18T08:10:00Z",
          "durationSeconds": 135,
          "scorePercent": 40,
          "passed": false,
          "earnedXp": 0
        }
      ]
    }
  ]
}
```

- `totalElements` is the number of matched students; `totalAttempts` is the number of matched
  attempts; `totalPages = ceil(totalElements / size)`, or `0` when `totalElements = 0`.
  No filter matches on a real lesson keeps the live `lessonId` with totals `0` and `content: []`.
  A revision-only lesson returns `lessonId: null`, zero totals/pages, and `content: []`.

## 4. Teacher lazy attempt detail

`GET /api/teacher/quiz-attempts/{attemptId}` (role `TEACHER`)

- Owner-only: missing attempt, attempt belonging to another teacher's course/lesson, or placement
  test attempt -> `404 Quiz attempt not found.` Student role is rejected with `403`.
- Fetched lazily when a teacher opens an attempt; the list endpoint carries no per-question answers.
- Returns metadata (`attemptId`, `lessonId`, `studentId`, `studentFullName`, `studentEmail`,
  `attemptNumber`, `submittedAt`, `durationSeconds` nullable, `scorePercent`, `passed`,
  `earnedXp`) and `answers` ordered by question order index then question ID. Each answer includes
  `questionId`, `type`, `questionText`, `answerText`, `selectedOptionId`, `selectedOptionText`,
  `correct`, `scorePercent`, `earnedXp`, `feedback`, `correctAnswer`, `correctOptionId`,
  `correctOptionText`, `explanation`.
- Teacher detail is always full and independent of the student's result-review gate because the
  endpoint is teacher-only and the teacher owns the content.

## 5. Student quiz result review gate (related behavior)

- Full review unlocks when the student has any passing attempt for the lesson or reaches **5
  failed attempts** for that student + lesson (counted across all enrollments/attempts; historical
  failed attempts count; unlocking is permanent and retroactive, including the 5th failed
  submission itself).
- Before unlock, student submit and attempt retrieval responses stay neutral: questions and
  submitted answers remain visible, while per-answer correctness, score/XP, grading method,
  feedback, correct answer/option, and explanation are `null`/omitted. Overall score, pass/fail,
  progress, and stats remain visible and unchanged.
- Mistake-review pool listing (`GET /api/student/mistake-review/questions`) and creation of new
  mistake-review sessions (`POST /api/student/mistake-review/sessions`) use the same pass-or-5-
  failures gate; questions from lessons that have not unlocked full review are excluded. Existing
  grandfathered mistake-review sessions keep their behavior.
- Teacher analytics list/detail responses are not redacted by this student gate.
