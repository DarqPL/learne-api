# Placement assessment and course-route API

Indicative, objective placement for Vocabulary, Grammar, Reading, and Listening. Results are
performance bands, not certified CEFR placement. Writing is not assessed.

## Attempt contract

| Endpoint | Purpose |
| --- | --- |
| `GET /api/student/placement/status` | `placementCompleted`, active attempt id, skipped flag, `canGenerateRecommendations`, reason |
| `POST /api/student/placement/skip` | Records a preference; does not create a result |
| `POST /api/student/placement/start` | Starts or resumes the current attempt |
| `GET /api/student/placement/attempts/{attemptId}` | Resumes the same immutable item set |
| `POST /api/student/placement/attempts/{attemptId}/submit` | Submits answers and returns raw counts plus skill profiles |

### Version 2 (current)

- Exactly 72 items: 3 approved questions in each of 24 skill/level cells
  (`VOCABULARY`, `GRAMMAR`, `READING`, `LISTENING` × `A1`–`C2`).
- `durationSeconds = 2700` (45 minutes). Late submissions are rejected.
- Quota is checked before any attempt row is persisted. If any cell has fewer than three
  eligible items, start fails with a message naming the skill and level. No substitution.
- The attempt stores immutable snapshots: question text/type, skill, CEFR level, knowledge
  point, option text/order/correctness, correct-answer marker, and approved Listening audio
  reference. Edits or approval withdrawal affect future selection, not an existing attempt.
- Student-facing attempt payloads never expose answer keys, correctness flags, explanations,
  or Listening transcripts.

`PlacementQuestionResponse` includes `skill`, `cefrLevel`, `knowledgePoint`,
`listeningAudioUrl`, and `listeningAudioPublicId`. Listening audio is served through the
existing authorized media rules. Playback may be retried without invalidating the attempt.

### Version 1 (legacy)

Existing and in-progress 20-question attempts keep `formatVersion: 1` and legacy scoring.
They remain readable, are never converted to six-level profiles, and their missing cells are
not treated as zero. New starts use version 2 only; the two formats are not mixed.

Legacy submit responses now report the real attempt totals (`totalCorrect` = correct answers,
`totalItems` = items in the attempt), `writingStatus = "NOT_ASSESSED"`, and only the four
assessed skills in `skillStats` (legacy Writing rows are excluded from the assessed list).
`scorePercent` keeps its historical legacy meaning.

## Item authoring requirements

An item is eligible only when all of the following hold:

- Question `skillType` is one of the four assessed skills and agrees with the owning lesson
  `skillType`. Course type is not used to infer skill.
- Question `cefrLevel` is set to the authored level. It is never inferred from course level or
  the legacy `difficulty` string.
- `knowledgePoint` is non-blank.
- The type is objectively gradable (`MULTIPLE_CHOICE`, `TRUE_FALSE`, `FILL_BLANK`,
  `WORD_ORDER`). Choice items have at least two active options and exactly one correct option;
  other objective types have a non-blank deterministic correct answer.
- The question, owning lesson, and owning course are `APPROVED`, and the lesson has
  `isPlacementTest = true`.
- Listening lessons have both `audioUrl` and `audioPublicId`; the public ID must be managed
  under `learne/course-audio/` or `learne/listening-audio/`.

Authored content must be level-appropriate by CEFR descriptor. This is a reviewed MVP bank,
not a statistically calibrated item pool.

## Score profile

`SubmitPlacementResponse` always includes `totalCorrect`, `totalItems`, `writingStatus`
(`NOT_ASSESSED`), and `skillProfiles`. Each skill profile reports:

- `indicativeBand`
- `confidence` (`HIGH`, `LOW`, or `INSUFFICIENT_EVIDENCE`)
- raw `correctCount` / `totalCount`
- per-level `cells` with `correctCount`, `totalCount`, `answeredCount`, `passed`
- `weakKnowledgePoints`

Rules (MVP heuristic):

- A cell passes at 2/3 or 3/3.
- A skill band is the highest level reached by the contiguous sequence starting at A1 where
  every cell passes. A pass after a lower-level fail does not advance the band and sets
  `LOW` confidence.
- A failed A1 cell yields `BELOW_A1_OR_INSUFFICIENT_EVIDENCE`.
- A missing or incomplete required cell yields `INSUFFICIENT_EVIDENCE`, never zero.
- Skipped items count as incorrect for `correctCount` but are excluded from
  `answeredCount` and from demonstrated weaknesses.
- `scorePercent` remains for display continuity only and must not be presented as a single
  CEFR score.

## Course recommendations

`POST /api/student/course-recommendations/generate` accepts an optional `maxItems`. Evidence
is chosen in this order:

1. The latest submitted version 2 placement profile.
2. History-only evidence when placement is absent and either (a) at least one enrollment is
   `COMPLETED`, or (b) submitted quiz attempts contain graded answers covering at least two
   distinct supported skills. Draft/in-progress attempts and repeated answers in one skill do
   not qualify.

The request identifies `evidenceSource` as `PLACEMENT` or `LEARNING_HISTORY` and never
fabricates placement bands from history. Writing is `NOT_ASSESSED`.

Candidates are approved, non-placement courses with at least one approved non-placement
lesson. At most 100 are sent to the AI service, selected deterministically by evidence-gap
coverage, knowledge-point/topic overlap, and course ID. Returned IDs are revalidated against
the exact submitted set immediately before persistence: unknown IDs, duplicates, and invalid
scores are discarded, and valid siblings are kept. A malformed AI response as a whole (null
body or missing recommendation array) is a controlled service-unavailable error, not
`NO_MATCH`.

Per-skill `skillStats` sent to the AI service use answered-based counts: a skill with zero
answered items is sent as `totalCount = 0`, `correctCount = 0`, `scorePercent = null`, never as
"0 of 18". Full presented/answered totals remain in `skillProfiles.cells`.

`GET /api/student/course-recommendations/current` returns the persisted active path. On a
matched generation, the previous active path is replaced only after validation. Historical
paths remain readable.

### `NO_MATCH`

A successful guidance-only response has:

- `status = "NO_MATCH"`
- `id = null`, `items = []`
- `guidance.evidenceSource`, strengths, improvement areas, uncertainty notes,
  `practiceSuggestion`, `writingStatus`, `noMatchingCourse = true`, and a no-match notice

No active path is created or replaced. AI timeouts, malformed responses, and provider errors
are not `NO_MATCH`; they return the controlled service-unavailable error.

Guidance is backend-owned and derived from validated scores and catalog coverage. A skill
without measurement is reported as uncertain, never as a weakness, and Writing is never
reported as a measured weakness. The route response may still carry the legacy `weaknesses`
array for payload compatibility, but the frontend does not render AI-authored weaknesses as
assessment facts; only backend `guidance` is shown for assessment-facing text.

## AI contract rollout

The backend → AI recommendation payload is validated by the AI service with an exact-shape
contract: every field is required, extra fields are rejected, and list limits are enforced
(for example, at most 20 weak knowledge points per list). The backend caps every list to the
same limits before sending. Deploy backend and AI-service changes together, or let the AI
service first accept both the old and new shapes for a transitional window. Neither side can
be rolled alone: a backend-first rollout sends fields an older exact-shape validator rejects,
and an AI-first rollout rejects the older backend's missing fields. For a manual cross-check,
run the AI service test fixture (`_course_recommendation_payload` in
`ai-service/tests/test_app.py`) through the validator, or capture a backend
`AiCourseRecommendationRequest` JSON and POST it to the AI endpoint in a non-production
environment.

## Student catalog visibility

The placement bank is approved content used only for selection. It is intentionally not a
student-visible course:

- The seed stores the bank course with `published_at = NULL` (while keeping `status = APPROVED`).
- `GET /api/student/courses` excludes approved courses without a published timestamp and
  courses with no approved non-placement lesson.
- `GET /api/student/courses/{id}` applies the same rule, so a placement-only course returns
  `404 Course not found.`
- `POST /api/student/courses/{id}/enroll` uses the same student-visible lookup, so it returns
  the same 404 and creates no enrollment or lesson progress.
- Lesson quiz read/submit rejects placement lessons with `404 Lesson not found.` even when a
  stale enrollment or progress row exists. Historical `GET /api/student/quiz-attempts/{id}` also
  returns `404 Quiz attempt not found.` for an attempt on a placement lesson, and the mistake-review
  pool excludes placement-lesson questions.
- Teacher/admin content queries are unchanged and can still inspect the bank.

This prevents students from browsing or opening the assessment bank as an ordinary free course
and reading item feedback/answer keys. Student-facing placement payloads still never expose
answer keys, correctness flags, explanations, or Listening transcripts.

## Seed fixture

The approved dev bank and its additive seed are documented in
[`../database/README-placement-seed.md`](../database/README-placement-seed.md).
