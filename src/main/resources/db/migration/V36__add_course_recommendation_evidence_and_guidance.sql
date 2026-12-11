-- Recommendation paths persist a snapshot of the evidence source and the backend-owned guidance that
-- was shown when the path was generated. Historical rows stay null: evidence/guidance were never
-- stored and must not be fabricated on read.
ALTER TABLE course_recommendation_paths ADD COLUMN evidence_source VARCHAR(50);
ALTER TABLE course_recommendation_paths ADD COLUMN guidance_json TEXT;
ALTER TABLE course_recommendation_paths ADD CONSTRAINT ck_course_recommendation_paths_evidence_source
    CHECK (evidence_source IS NULL OR evidence_source IN ('PLACEMENT', 'LEARNING_HISTORY'));
