-- Placement items need authoritative skill and CEFR metadata. These columns are additive and
-- nullable so existing content remains readable; placement eligibility requires them to be set.
ALTER TABLE questions ADD COLUMN skill_type VARCHAR(50);
ALTER TABLE questions ADD COLUMN cefr_level VARCHAR(10);

ALTER TABLE question_revisions ADD COLUMN skill_type VARCHAR(50);
ALTER TABLE question_revisions ADD COLUMN cefr_level VARCHAR(10);

-- Existing items inherit the owning lesson skill (never the course type). CEFR level is not inferred
-- from course level or the legacy difficulty string and therefore stays null until authored.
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

CREATE INDEX idx_questions_skill_level ON questions(skill_type, cefr_level);
CREATE INDEX idx_question_revisions_skill_level ON question_revisions(skill_type, cefr_level);
