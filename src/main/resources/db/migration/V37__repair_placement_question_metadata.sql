-- Repair placement question metadata for development databases that applied an earlier revision of
-- V34 (before authoritative skill tagging and the wider CEFR column were finalised). Fresh databases
-- already contain these columns from V34, so every statement is additive and idempotent.
--
-- Why this migration ships: the dev database that the placement seed was authored against had a
-- Flyway history entry for V34 that predated the final working-tree V34 (it added only
-- cefr_level, not skill_type/indexes). Editing an applied migration is forbidden, so V37 performs
-- the same additive repair with IF NOT EXISTS guards. On a fresh database it is a no-op; on the
-- affected dev database it restores the columns and indexes V34 would have created. It does not
-- change existing column semantics or delete data.
ALTER TABLE questions ADD COLUMN IF NOT EXISTS skill_type VARCHAR(50);
ALTER TABLE question_revisions ADD COLUMN IF NOT EXISTS skill_type VARCHAR(50);
ALTER TABLE questions ADD COLUMN IF NOT EXISTS cefr_level VARCHAR(10);
ALTER TABLE question_revisions ADD COLUMN IF NOT EXISTS cefr_level VARCHAR(10);

-- Widen CEFR metadata to the authoritative VARCHAR(10) shape. ALTER COLUMN TYPE is idempotent.
ALTER TABLE questions ALTER COLUMN cefr_level TYPE VARCHAR(10);
ALTER TABLE question_revisions ALTER COLUMN cefr_level TYPE VARCHAR(10);

-- Existing items inherit the owning lesson skill; CEFR level is never inferred from course level or
-- the legacy difficulty string.
UPDATE questions
SET skill_type = (SELECT lessons.skill_type FROM lessons WHERE lessons.id = questions.lesson_id)
WHERE skill_type IS NULL;

UPDATE question_revisions
SET skill_type = (
    SELECT lesson_revisions.skill_type
    FROM lesson_revisions
    WHERE lesson_revisions.id = question_revisions.lesson_revision_id
)
WHERE skill_type IS NULL;

CREATE INDEX IF NOT EXISTS idx_questions_skill_level ON questions(skill_type, cefr_level);
CREATE INDEX IF NOT EXISTS idx_question_revisions_skill_level ON question_revisions(skill_type, cefr_level);
