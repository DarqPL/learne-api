-- Review-only correction for the Topic 5 exchange-window anchor; apply only after explicit approval.
-- Target course_id=241, revision_id=43, topic_id=1653, topic_revision_id=288, lesson_id=5058, lesson_revision_id=885, question_id=57204, question_revision_id=8853
BEGIN;
DO $a2_reading_topic_five_exchange_correction$
DECLARE
    v_course_id BIGINT := 241;
    v_revision_id BIGINT := 43;
    v_topic_id BIGINT := 1653;
    v_topic_revision_id BIGINT := 288;
    v_lesson_id BIGINT := 5058;
    v_lesson_revision_id BIGINT := 885;
    v_question_id BIGINT := 57204;
    v_question_revision_id BIGINT := 8853;
    v_teacher_email TEXT := $learne_topic_five_teacher_email_b9f93d58c552$doan.thu.trang@learne.local$learne_topic_five_teacher_email_b9f93d58c552$;
    v_lesson_title TEXT := $learne_topic_five_lesson_title_41b37dc67319$A Return or Exchange Notice$learne_topic_five_lesson_title_41b37dc67319$;
    v_question_text TEXT := $learne_topic_five_question_text_38c264787bc9$How long is the exchange period?$learne_topic_five_question_text_38c264787bc9$;
    v_old_content TEXT := $learne_topic_five_old_content_d7a3a03902a6$Fictional practice return and exchange notice - Willow Street Shop.
This notice is invented for A2 reading practice and is not a real store policy.
For a return, bring the receipt within 14 days of purchase.
The item must be unused and in its original box.
For an exchange, bring the receipt within 7 days.
Exchange items must also be unused and in the original box.
Ask a shop assistant at the counter for help.$learne_topic_five_old_content_d7a3a03902a6$;
    v_new_content TEXT := $learne_topic_five_new_content_04a752d8b571$Fictional practice return and exchange notice - Willow Street Shop.
This notice is invented for A2 reading practice and is not a real store policy.
For a return, bring the receipt within 14 days of purchase.
The item must be unused and in its original box.
For an exchange, bring the receipt within 7 days of purchase.
Exchange items must also be unused and in the original box.
Ask a shop assistant at the counter for help.$learne_topic_five_new_content_04a752d8b571$;
    v_old_explanation TEXT := $learne_topic_five_old_explanation_e0ccdd2dbe05$For an exchange, bring the receipt within 7 days. The notice gives an exchange period of 7 days.$learne_topic_five_old_explanation_e0ccdd2dbe05$;
    v_new_explanation TEXT := $learne_topic_five_new_explanation_07fa6bcb2a2d$For an exchange, bring the receipt within 7 days of purchase. The notice gives an exchange period of 7 days.$learne_topic_five_new_explanation_07fa6bcb2a2d$;
    v_match_count INTEGER;
    v_updated_count INTEGER;
BEGIN
    PERFORM 1 FROM courses c WHERE c.id=v_course_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Target course ID does not exist';
    END IF;
    PERFORM 1 FROM course_revisions cr
    WHERE cr.id=v_revision_id AND cr.course_id=v_course_id
    FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Target revision ID does not belong to the target course';
    END IF;
    IF NOT EXISTS (
        SELECT 1
        FROM courses c
        JOIN users u ON u.id=c.teacher_id
        JOIN course_revisions cr ON cr.course_id=c.id
        WHERE c.id=v_course_id AND c.teacher_id=u.id
          AND u.email=v_teacher_email AND u.role='TEACHER' AND u.is_active AND NOT u.is_locked
          AND c.name='A2 Reading: Everyday English' AND c.type='READING' AND c.level='A2'
          AND c.status='DRAFT' AND c.published_at IS NULL
          AND cr.id=v_revision_id AND cr.teacher_id=u.id AND cr.name=c.name
          AND cr.type='READING' AND cr.level='A2' AND cr.status='DRAFT'
          AND cr.published_at IS NULL
          AND cr.revision_number=(SELECT max(latest.revision_number)
              FROM course_revisions latest WHERE latest.course_id=c.id)
    ) THEN
        RAISE EXCEPTION 'Target teacher, course, or latest draft revision identity mismatch';
    END IF;

    SELECT count(*) INTO v_match_count
    FROM topics t
    JOIN topic_revisions tr ON tr.source_topic_id=t.id
    WHERE t.id=v_topic_id AND tr.id=v_topic_revision_id
      AND t.course_id=v_course_id AND tr.revision_id=v_revision_id
      AND t.name='Shopping and Product Information' AND tr.name=t.name
      AND t.order_index=5 AND tr.order_index=5;
    IF v_match_count <> 1 THEN
        RAISE EXCEPTION 'Topic 5 source and revision identity mismatch';
    END IF;
    PERFORM 1 FROM topics t WHERE t.id=v_topic_id FOR UPDATE;
    PERFORM 1 FROM topic_revisions tr WHERE tr.id=v_topic_revision_id FOR UPDATE;

    SELECT count(*) INTO v_match_count
    FROM lessons l
    JOIN lesson_revisions lr ON lr.source_lesson_id=l.id
    WHERE l.id=v_lesson_id AND lr.id=v_lesson_revision_id
      AND l.topic_id=v_topic_id AND lr.topic_revision_id=v_topic_revision_id
      AND l.order_index=4 AND lr.order_index=4
      AND l.title=v_lesson_title AND lr.title=l.title
      AND l.content=v_old_content AND lr.content=v_old_content;
    IF v_match_count <> 1 THEN
        RAISE EXCEPTION 'Exchange notice source and revision are not in the expected original state';
    END IF;

    SELECT count(*) INTO v_match_count
    FROM questions q
    JOIN question_revisions qr ON qr.source_question_id=q.id
    WHERE q.id=v_question_id AND qr.id=v_question_revision_id
      AND q.lesson_id=v_lesson_id AND qr.lesson_revision_id=v_lesson_revision_id
      AND q.question_text=v_question_text AND qr.question_text=q.question_text
      AND q.knowledge_point='exchange-window' AND qr.knowledge_point=q.knowledge_point
      AND q.correct_answer='7 days' AND qr.correct_answer=q.correct_answer
      AND q.explanation=v_old_explanation AND qr.explanation=v_old_explanation;
    IF v_match_count <> 1 THEN
        RAISE EXCEPTION 'Exchange-window question source and revision are not in the expected original state';
    END IF;

    UPDATE lessons
    SET content=v_new_content
    WHERE id=v_lesson_id AND topic_id=v_topic_id AND content=v_old_content;
    GET DIAGNOSTICS v_updated_count = ROW_COUNT;
    IF v_updated_count <> 1 THEN
        RAISE EXCEPTION 'Expected exactly one source lesson to update';
    END IF;
    UPDATE lesson_revisions
    SET content=v_new_content
    WHERE id=v_lesson_revision_id AND topic_revision_id=v_topic_revision_id
      AND source_lesson_id=v_lesson_id AND content=v_old_content;
    GET DIAGNOSTICS v_updated_count = ROW_COUNT;
    IF v_updated_count <> 1 THEN
        RAISE EXCEPTION 'Expected exactly one lesson revision to update';
    END IF;
    UPDATE questions
    SET explanation=v_new_explanation
    WHERE id=v_question_id AND lesson_id=v_lesson_id
      AND knowledge_point='exchange-window' AND correct_answer='7 days'
      AND explanation=v_old_explanation;
    GET DIAGNOSTICS v_updated_count = ROW_COUNT;
    IF v_updated_count <> 1 THEN
        RAISE EXCEPTION 'Expected exactly one source question to update';
    END IF;
    UPDATE question_revisions
    SET explanation=v_new_explanation
    WHERE id=v_question_revision_id AND lesson_revision_id=v_lesson_revision_id
      AND source_question_id=v_question_id AND knowledge_point='exchange-window'
      AND correct_answer='7 days' AND explanation=v_old_explanation;
    GET DIAGNOSTICS v_updated_count = ROW_COUNT;
    IF v_updated_count <> 1 THEN
        RAISE EXCEPTION 'Expected exactly one question revision to update';
    END IF;
END $a2_reading_topic_five_exchange_correction$;
COMMIT;
