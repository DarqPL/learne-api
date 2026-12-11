# Placement assessment bank seed

Additive, idempotent seed for the version 2 placement assessment: 24 approved placement
lessons (4 skills × 6 CEFR levels), 3 objective questions per lesson (72 items), and 6
managed Listening clips (A1–C2) uploaded to `learne/listening-audio/`.

This seed does **not** reset, truncate, or delete business data. Existing courses, teachers,
learners, enrollments, and attempts survive. Re-running it updates only the rows it owns:
the course named `Learne Placement Assessment Bank`, its topic, its lessons, their questions,
and their options. Extra rows left by an older revision of this seed are hidden/deactivated
rather than deleted.

The bank course stays `APPROVED` because placement selection requires approved content, but it
is seeded with `published_at = NULL` and is intentionally **not student-visible**. The student
catalog and student course-detail queries exclude any course without at least one approved
non-placement lesson. Direct enrollment uses the same student-visible lookup, so
`POST /api/student/courses/{id}/enroll` returns `404 Course not found.` for the bank and creates
no enrollment or lesson progress. As defense in depth, lesson quiz read and submit reject
placement lessons (`404 Lesson not found.`) even if a stale enrollment exists.

Option presentation rotates deterministically: across the 72 items the correct option appears
18 times in each of the four positions. The generated SQL also fails its postflight if any
seeded item does not have exactly four active options, exactly one correct option, and a
`correct_answer` matching that option's text.

The legacy `build_realistic_seed.py` generator is separate and destructive; do not run it to
apply this bank. It also predates the four-skill/72-item contract (its placement rows include
Writing and use the old 20-question shape where present).

## Files

| File | Role |
| --- | --- |
| `scripts/build_placement_seed.py` | Canonical 24-cell content, validation, SQL renderer |
| `scripts/test_build_placement_seed.py` | Fixture, audio-reference, completeness, and SQL tests |
| `database/realistic-content/placement-listening-manifest.json` | Six TTS transcripts plus uploaded `audioPublicId`/`audioUrl` |
| `database/seed-placement-bank.sql` | Generated additive seed; apply in one transaction |

## Build

Run from `backend/`:

```powershell
python -m pytest scripts/test_build_placement_seed.py -q
python scripts/build_placement_seed.py
```

The builder aborts instead of writing SQL when any cell is missing, a cell does not have
exactly three questions, a question does not have four distinct options and exactly one
correct answer, a Reading passage is too short for its level, a Listening lesson lacks an
uploaded managed audio reference, or any CEFR level is missing a clip.

## Audio

The six clips use the existing `generate_listening_audio.py` (edge-tts + Cloudinary) path with
credentials from `../infra/.env`:

```powershell
python scripts/generate_listening_audio.py `
  --manifest database/realistic-content/placement-listening-manifest.json `
  --output-dir database/realistic-content/generated-audio `
  --env-file ../infra/.env `
  --folder learne/listening-audio
```

This synthesizes the MP3s, uploads them, and writes the real `audioPublicId` and HTTPS
`audioUrl` back into the placement manifest. Generated MP3s are git-ignored; the manifest is
the durable reference. Do not hand-write public IDs.

The seed SQL contains the downloaded manifest values. Regenerate SQL after any audio
re-upload so the lesson references stay aligned.

## Apply

From the repository root, with the dev Postgres container running:

```powershell
cmd /c "docker compose --env-file infra/.env -f infra/docker-compose.dev.yml exec -T postgres psql -v ON_ERROR_STOP=1 -U learne -d learne < backend\database\seed-placement-bank.sql"
```

The SQL wraps everything in `BEGIN;` / `COMMIT;` and raises an exception in a postflight block
if the expected 24 approved lessons, 24 complete cells, 72 approved items, or 6 authorized
Listening clips are not present. With `ON_ERROR_STOP=1`, a failed postflight rolls the whole
transaction back.

### Schema prerequisite

The seed requires the placement metadata/snapshot migrations (`V34`–`V37`). A development
database that applied an earlier revision of `V34` may have `cefr_level` but no
`skill_type`; `V37` repairs that additively (it uses `IF NOT EXISTS` for the columns and
indexes). If Flyway reports a checksum mismatch for the older `V34` application, run a
Flyway `repair` before `migrate` (repair updates recorded checksums only; it does not change
data). On a fresh database `V37` is a no-op.

## Production provisioning

The production database has no dev teacher and no dev Cloudinary assets, and `POST
/placement/start` returns `400` until every skill/level cell has three eligible approved
items. Provision the bank once per environment:

1. **Upload the six Listening clips to the production Cloudinary account.**
   Run the existing generator with the production credentials/env file (not `infra/.env` for
   dev), keeping the `learne/listening-audio` folder and manifest transcripts:

   ```powershell
   python scripts/generate_listening_audio.py `
     --manifest database/realistic-content/placement-listening-manifest.json `
     --output-dir database/realistic-content/generated-audio `
     --env-file path\to\production.env `
     --folder learne/listening-audio
   ```

   This uploads the clips and writes the production `audioPublicId`/`audioUrl` values back
   into the manifest. The `learne/listening-audio/` prefix is required by the authorized
   media rule; do not hand-write IDs or reuse dev Cloudinary URLs in production.

2. **Regenerate `seed-placement-bank.sql` before applying it.** Step 1 rewrites the manifest
   with the production Cloudinary `audioPublicId`/`audioUrl` values, but the committed
   `database/seed-placement-bank.sql` embeds the **development** Cloudinary URLs. Applying the
   committed file to production would leave the bank pointing at dev media. Regenerate it from
   the updated manifest:

   ```powershell
   # Optional: pin a production owner (otherwise the SQL resolves one at apply time).
   $env:PLACEMENT_SEED_OWNER_EMAIL = "placement-owner@your-domain"
   python scripts/build_placement_seed.py
   Remove-Item Env:\PLACEMENT_SEED_OWNER_EMAIL
   ```

   > **Warning:** Do not apply the repository's committed seed SQL to production without this
   > regeneration. It contains the dev Cloudinary audio URLs, so Listening playback would use
   > the wrong cloud/account. Likewise, do not commit a production-generated SQL file or a
   > production-specific `ownerEmail`.

   At apply time the regenerated SQL chooses the owner in this order and never fabricates a
   user:

   1. explicit `PLACEMENT_SEED_OWNER_EMAIL` (baked into the payload when set);
   2. the existing `doan.thu.trang@learne.local` teacher;
   3. the first active `TEACHER`;
   4. the first active `ADMIN`.

   If no active teacher/admin exists it raises `PLACEMENT_SEED_OWNER_MISSING` and rolls back.
   An active `ADMIN` reviewer is also required (`PLACEMENT_SEED_REVIEWER_MISSING`).

3. **Apply the SQL** inside the generated transaction with fail-closed error handling:

   ```powershell
   psql "$env:DATABASE_URL" -v ON_ERROR_STOP=1 -f backend\database\seed-placement-bank.sql
   ```

   The postflight raises and rolls back unless it sees 24 approved placement lessons, 24
   complete cells, 72 approved items, the option/answer invariant, and 6 authorized Listening
   clips. The bank stays `APPROVED` with `published_at = NULL`, so it is not student-visible.

4. **Verify readiness globally.** Placement selection is global (it is not scoped to the bank
   course), so the check must be too. The query below returns 24 rows (4 skills × 6 levels)
   with `eligible_items` and `authorized_listening_clips`; every row must be `READY`. A
   Listening item is counted in its cell only when the owning lesson has a non-blank
   `audio_url` and a managed `audio_public_id` under `learne/course-audio/` or
   `learne/listening-audio/`, matching `PlacementItemEligibility`. The clip count is the number
   of distinct authorized public IDs.

   ```sql
   WITH skills(skill) AS (
       VALUES ('VOCABULARY'), ('GRAMMAR'), ('READING'), ('LISTENING')
   ),
   levels(level) AS (
       VALUES ('A1'), ('A2'), ('B1'), ('B2'), ('C1'), ('C2')
   ),
   eligible AS (
       SELECT l.skill_type AS skill, q.cefr_level AS level, count(*) AS items
       FROM questions q
       JOIN lessons l ON l.id = q.lesson_id
       JOIN topics t ON t.id = l.topic_id
       JOIN courses c ON c.id = t.course_id
       WHERE c.status = 'APPROVED'
         AND l.is_placement_test
         AND l.status = 'APPROVED'
         AND q.status = 'APPROVED'
         AND q.skill_type = l.skill_type
         AND q.skill_type IN ('VOCABULARY', 'GRAMMAR', 'READING', 'LISTENING')
         AND q.cefr_level IN ('A1', 'A2', 'B1', 'B2', 'C1', 'C2')
         AND q.knowledge_point IS NOT NULL
         AND btrim(q.knowledge_point) <> ''
         AND q.type IN ('MULTIPLE_CHOICE', 'TRUE_FALSE', 'FILL_BLANK', 'WORD_ORDER')
         AND (
             q.skill_type <> 'LISTENING'
             OR (
                 COALESCE(btrim(l.audio_url), '') <> ''
                 AND l.audio_public_id ~ '^learne/(course-audio|listening-audio)/[A-Za-z0-9_-]+$'
             )
         )
         AND (
             (
                 q.type IN ('MULTIPLE_CHOICE', 'TRUE_FALSE')
                 AND (SELECT count(*) FROM question_options o
                      WHERE o.question_id = q.id AND o.is_active) >= 2
                 AND (SELECT count(*) FROM question_options o
                      WHERE o.question_id = q.id AND o.is_active AND o.is_correct) = 1
             )
             OR (
                 q.type IN ('FILL_BLANK', 'WORD_ORDER')
                 AND q.correct_answer IS NOT NULL
                 AND btrim(q.correct_answer) <> ''
             )
         )
       GROUP BY l.skill_type, q.cefr_level
   ),
   grid AS (
       SELECT s.skill, lv.level, COALESCE(e.items, 0) AS eligible_items
       FROM skills s
       CROSS JOIN levels lv
       LEFT JOIN eligible e ON e.skill = s.skill AND e.level = lv.level
   ),
   clips AS (
       SELECT count(DISTINCT l.audio_public_id) AS authorized_listening_clips
       FROM lessons l
       JOIN topics t ON t.id = l.topic_id
       JOIN courses c ON c.id = t.course_id
       WHERE c.status = 'APPROVED'
         AND l.is_placement_test
         AND l.status = 'APPROVED'
         AND l.skill_type = 'LISTENING'
         AND COALESCE(btrim(l.audio_url), '') <> ''
         AND l.audio_public_id ~ '^learne/(course-audio|listening-audio)/[A-Za-z0-9_-]+$'
   )
   SELECT g.skill,
          g.level,
          g.eligible_items,
          c.authorized_listening_clips,
          CASE
              WHEN g.eligible_items >= 3 AND c.authorized_listening_clips >= 6 THEN 'READY'
              ELSE 'NOT_READY'
          END AS readiness
   FROM grid g
   CROSS JOIN clips c
   ORDER BY g.skill, g.level;
   -- expected: 24 rows, all readiness = READY (eligible_items >= 3, six distinct authorized Listening clips)
   ```

   A one-row summary is also useful for automation:

   ```sql
   -- Same CTEs as above, replacing the final SELECT with:
   SELECT count(*) FILTER (WHERE g.eligible_items < 3) AS deficient_cells,
          min(g.eligible_items) AS min_eligible_items,
          max(c.authorized_listening_clips) AS authorized_listening_clips
   FROM grid g CROSS JOIN clips c;
   -- expected: deficient_cells = 0, min_eligible_items >= 3, authorized_listening_clips = 6
   ```

   `POST /api/student/placement/start` still fails with a message naming the skill and level
   if a cell is short or a Listening lesson lacks authorized audio; this query catches that
   before students do.

## Verification

Dev run before/after (the +deltas are exactly this seed):

| Table | Before | After |
| --- | --- | --- |
| `courses` | 9 | 10 |
| `topics` | 41 | 42 |
| `lessons` | 124 | 148 |
| `questions` | 1172 | 1244 |
| `question_options` | 4688 | 4976 |

```sql
SELECT l.skill_type, q.cefr_level, count(*) AS items
FROM questions q
JOIN lessons l ON l.id = q.lesson_id
JOIN topics t ON t.id = l.topic_id
JOIN courses c ON c.id = t.course_id
WHERE c.name = 'Learne Placement Assessment Bank'
  AND l.is_placement_test
  AND l.status = 'APPROVED'
  AND q.status = 'APPROVED'
GROUP BY l.skill_type, q.cefr_level
ORDER BY l.skill_type, q.cefr_level;
-- expected: 24 rows, every items = 3

-- Global eligibility check across all approved courses (the cell count placement start uses).
-- Every one of the 24 skill/level cells must have >= 3 eligible approved items.
SELECT l.skill_type, q.cefr_level, count(*) AS eligible_items
FROM questions q
JOIN lessons l ON l.id = q.lesson_id
JOIN topics t ON t.id = l.topic_id
JOIN courses c ON c.id = t.course_id
WHERE c.status = 'APPROVED'
  AND l.is_placement_test
  AND l.status = 'APPROVED'
  AND q.status = 'APPROVED'
  AND q.skill_type = l.skill_type
  AND q.skill_type IN ('VOCABULARY', 'GRAMMAR', 'READING', 'LISTENING')
  AND q.cefr_level IS NOT NULL
  AND q.knowledge_point IS NOT NULL
  AND btrim(q.knowledge_point) <> ''
GROUP BY l.skill_type, q.cefr_level
ORDER BY l.skill_type, q.cefr_level;
-- expected: 24 rows, each eligible_items >= 3 (dev: exactly 3)

SELECT id, status, published_at, pricing_type
FROM courses
WHERE name = 'Learne Placement Assessment Bank';
-- expected: APPROVED, published_at IS NULL, FREE (deliberately not student-visible)

SELECT o.order_index AS correct_position, count(*) AS items
FROM questions q
JOIN lessons l ON l.id = q.lesson_id
JOIN topics t ON t.id = l.topic_id
JOIN courses c ON c.id = t.course_id
JOIN question_options o ON o.question_id = q.id AND o.is_active AND o.is_correct
WHERE c.name = 'Learne Placement Assessment Bank'
  AND l.is_placement_test AND l.status = 'APPROVED' AND q.status = 'APPROVED'
GROUP BY o.order_index
ORDER BY o.order_index;
-- expected: positions 1..4, 18 items each

SELECT count(*) AS approved_items
FROM questions q
JOIN lessons l ON l.id = q.lesson_id
JOIN topics t ON t.id = l.topic_id
JOIN courses c ON c.id = t.course_id
WHERE c.name = 'Learne Placement Assessment Bank'
  AND l.is_placement_test AND l.status = 'APPROVED' AND q.status = 'APPROVED';
-- expected: 72

SELECT count(*) AS listening_clips
FROM lessons l
JOIN topics t ON t.id = l.topic_id
JOIN courses c ON c.id = t.course_id
WHERE c.name = 'Learne Placement Assessment Bank'
  AND l.skill_type = 'LISTENING'
  AND l.audio_public_id LIKE 'learne/listening-audio/%';
-- expected: 6

SELECT count(*) AS bad_questions
FROM questions q
JOIN lessons l ON l.id = q.lesson_id
JOIN topics t ON t.id = l.topic_id
JOIN courses c ON c.id = t.course_id
WHERE c.name = 'Learne Placement Assessment Bank'
  AND (
    (SELECT count(*) FROM question_options o WHERE o.question_id = q.id AND o.is_active) <> 4
    OR (SELECT count(*) FROM question_options o WHERE o.question_id = q.id AND o.is_active AND o.is_correct) <> 1
    OR q.correct_answer IS DISTINCT FROM (
      SELECT o.option_text FROM question_options o
      WHERE o.question_id = q.id AND o.is_active AND o.is_correct LIMIT 1
    )
  );
-- expected: 0
```

The bank is owned by `PLACEMENT_SEED_OWNER_EMAIL` when set, otherwise by the existing teacher
`doan.thu.trang@learne.local`, otherwise by the first active teacher/admin (see Production
provisioning). It is reviewed by the first active admin. The course has only placement lessons,
so it is excluded from course recommendation candidates and from the student catalog/course-detail
queries by the approved non-placement lesson rule; it is also unpublished (`published_at IS NULL`).
