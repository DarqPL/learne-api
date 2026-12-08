\set ON_ERROR_STOP on
BEGIN;
DO $repair_existing_topic_four$
DECLARE
    v_course_id BIGINT := 240;
    v_revision_id BIGINT := 41;
    v_topic_id BIGINT := 1641;
    v_topic_revision_id BIGINT := 264;
    v_teacher_id BIGINT;
    v_payload JSONB;
    v_lesson JSONB;
    v_question JSONB;
    v_option JSONB;
    v_lesson_id BIGINT;
    v_lesson_revision_id BIGINT;
    v_question_id BIGINT;
    v_question_revision_id BIGINT;
    v_order INTEGER;
BEGIN
    IF current_database() <> 'learne' THEN RAISE EXCEPTION 'unexpected database'; END IF;
    v_payload := pg_read_file('/tmp/listening-a2-batch-4-repair-payload.json')::jsonb;
    SELECT id INTO v_teacher_id FROM users
    WHERE email='tran.quoc.anh@learne.local' AND role='TEACHER' AND is_active AND NOT is_locked;
    IF v_teacher_id IS NULL OR NOT EXISTS (
        SELECT 1 FROM courses c JOIN course_revisions cr ON cr.course_id=c.id
        WHERE c.id=v_course_id AND c.teacher_id=v_teacher_id
          AND c.name='A2 Listening: Everyday Conversations with Tran Quoc Anh'
          AND c.level='A2' AND c.type='LISTENING' AND c.status='DRAFT' AND c.pricing_type='PAID'
          AND cr.id=v_revision_id AND cr.teacher_id=v_teacher_id AND cr.status='DRAFT'
          AND cr.pricing_type='PAID' AND cr.type='LISTENING' AND cr.level='A2'
    ) THEN RAISE EXCEPTION 'exact dev course/revision mismatch'; END IF;
    IF NOT EXISTS (SELECT 1 FROM topics WHERE id=v_topic_id AND course_id=v_course_id AND order_index=4 AND name='Food and Eating Out')
       OR NOT EXISTS (SELECT 1 FROM topic_revisions WHERE id=v_topic_revision_id AND source_topic_id=v_topic_id AND revision_id=v_revision_id AND order_index=4) THEN
        RAISE EXCEPTION 'exact existing topic/revision mismatch';
    END IF;
    IF (SELECT count(*) FROM lessons WHERE topic_id=v_topic_id) <> 4
       OR (SELECT count(*) FROM lesson_revisions lr JOIN lessons l ON l.id=lr.source_lesson_id WHERE l.topic_id=v_topic_id AND lr.topic_revision_id=v_topic_revision_id) <> 4
       OR (SELECT count(*) FROM questions q JOIN lessons l ON l.id=q.lesson_id WHERE l.topic_id=v_topic_id) <> 40
       OR (SELECT count(*) FROM question_revisions qr JOIN lesson_revisions lr ON lr.id=qr.lesson_revision_id JOIN lessons l ON l.id=lr.source_lesson_id WHERE l.topic_id=v_topic_id AND lr.topic_revision_id=v_topic_revision_id) <> 40
       OR (SELECT count(*) FROM question_options qo JOIN questions q ON q.id=qo.question_id JOIN lessons l ON l.id=q.lesson_id WHERE l.topic_id=v_topic_id) <> 160
       OR (SELECT count(*) FROM question_option_revisions qor JOIN question_revisions qr ON qr.id=qor.question_revision_id JOIN lesson_revisions lr ON lr.id=qr.lesson_revision_id JOIN lessons l ON l.id=lr.source_lesson_id WHERE l.topic_id=v_topic_id AND lr.topic_revision_id=v_topic_revision_id) <> 160 THEN
        RAISE EXCEPTION 'existing topic row counts differ from approved batch';
    END IF;
    UPDATE topics SET description=v_payload->>'topicDescription' WHERE id=v_topic_id;
    UPDATE topic_revisions SET name=v_payload->>'topicName', description=v_payload->>'topicDescription', order_index=4 WHERE id=v_topic_revision_id;

    FOR v_lesson IN SELECT value FROM jsonb_array_elements(v_payload->'lessons') LOOP
        SELECT id INTO v_lesson_id FROM lessons WHERE topic_id=v_topic_id AND order_index=(
            SELECT ordinality::integer FROM jsonb_array_elements(v_payload->'lessons') WITH ORDINALITY x(value,ordinality) WHERE value->>'title'=v_lesson->>'title'
        );
        SELECT lr.id INTO v_lesson_revision_id FROM lesson_revisions lr
        WHERE lr.source_lesson_id=v_lesson_id AND lr.topic_revision_id=v_topic_revision_id;
        IF v_lesson_id IS NULL OR v_lesson_revision_id IS NULL THEN RAISE EXCEPTION 'lesson identity/snapshot mismatch'; END IF;

        UPDATE lessons SET title=v_lesson->>'title', description=v_lesson->>'objective', content=v_lesson->>'content',
            audio_url=v_lesson->'audio'->>'audioUrl', audio_public_id=v_lesson->'audio'->>'audioPublicId'
        WHERE id=v_lesson_id;
        UPDATE lesson_revisions SET title=v_lesson->>'title', description=v_lesson->>'objective', content=v_lesson->>'content',
            audio_url=v_lesson->'audio'->>'audioUrl', audio_public_id=v_lesson->'audio'->>'audioPublicId'
        WHERE id=v_lesson_revision_id;

        FOR v_question IN SELECT value FROM jsonb_array_elements(v_lesson->'questions') WITH ORDINALITY x(value,ordinality) ORDER BY ordinality LOOP
            v_order := (SELECT ordinality::integer FROM jsonb_array_elements(v_lesson->'questions') WITH ORDINALITY x(value,ordinality) WHERE value->>'questionText'=v_question->>'questionText');
            SELECT id INTO v_question_id FROM questions WHERE lesson_id=v_lesson_id AND order_index=v_order;
            SELECT id INTO v_question_revision_id FROM question_revisions WHERE lesson_revision_id=v_lesson_revision_id AND order_index=v_order;
            IF v_question_id IS NULL OR v_question_revision_id IS NULL THEN RAISE EXCEPTION 'question identity/snapshot mismatch at lesson %, order %',v_lesson_id,v_order; END IF;
            UPDATE questions SET question_text=v_question->>'questionText', explanation=v_question->>'explanation', correct_answer=v_question->>'correctAnswer', knowledge_point=v_question->>'knowledgePoint', difficulty=v_question->>'difficulty' WHERE id=v_question_id;
            UPDATE question_revisions SET question_text=v_question->>'questionText', explanation=v_question->>'explanation', correct_answer=v_question->>'correctAnswer', knowledge_point=v_question->>'knowledgePoint', difficulty=v_question->>'difficulty' WHERE id=v_question_revision_id;
            FOR v_option IN SELECT value FROM jsonb_array_elements(v_question->'options') WITH ORDINALITY x(value,ordinality) ORDER BY ordinality LOOP
                v_order := (SELECT ordinality::integer FROM jsonb_array_elements(v_question->'options') WITH ORDINALITY x(value,ordinality) WHERE value->>'text'=v_option->>'text' AND value->>'isCorrect'=v_option->>'isCorrect');
                IF NOT EXISTS (SELECT 1 FROM question_options WHERE question_id=v_question_id AND order_index=v_order-1)
                   OR NOT EXISTS (SELECT 1 FROM question_option_revisions WHERE question_revision_id=v_question_revision_id AND order_index=v_order-2) THEN
                    RAISE EXCEPTION 'option identity/snapshot mismatch at question %, order %',v_question_id,v_order;
                END IF;
                UPDATE question_options SET option_text=v_option->>'text',is_correct=(v_option->>'isCorrect')::boolean WHERE question_id=v_question_id AND order_index=v_order-1;
                UPDATE question_option_revisions SET option_text=v_option->>'text',is_correct=(v_option->>'isCorrect')::boolean WHERE question_revision_id=v_question_revision_id AND order_index=v_order-2;
            END LOOP;
        END LOOP;
    END LOOP;
END $repair_existing_topic_four$;
COMMIT;
