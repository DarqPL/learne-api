-- Review-only correction for the Topic 6 food-fair opening-time question; apply only after explicit approval.
-- Target course_id=241, revision_id=43, topic_id=1654, topic_revision_id=289, lesson_id=5061, lesson_revision_id=888, question_id=57236, question_revision_id=8885
BEGIN;
DO $a2_reading_topic_six_question_correction$
DECLARE
    v_course_id BIGINT := 241;
    v_revision_id BIGINT := 43;
    v_topic_id BIGINT := 1654;
    v_topic_revision_id BIGINT := 289;
    v_lesson_id BIGINT := 5061;
    v_lesson_revision_id BIGINT := 888;
    v_question_id BIGINT := 57236;
    v_question_revision_id BIGINT := 8885;
    v_teacher_email TEXT := $learne_topic_six_teacher_email_b9f93d58c552$doan.thu.trang@learne.local$learne_topic_six_teacher_email_b9f93d58c552$;
    v_lesson_title TEXT := $learne_topic_six_lesson_title_646cb51fb881$A Food Fair Information Sheet$learne_topic_six_lesson_title_646cb51fb881$;
    v_lesson_content TEXT := $learne_topic_six_lesson_content_cbf112541acc$Fictional practice food fair sheet - Riverside Food Fair.
The fair is on Saturday at Maple Hall.
It opens at 10:00 and closes at 15:00.
The soup stall is open from 10:00 to 13:00, and its menu has tomato soup.
The fruit cup stall opens at 11:00 and closes at 15:00.
The bread stall is open from 12:00 to 15:00.
Music begins at 13:00 beside the main table.
Visitors can read stall menus at each table.$learne_topic_six_lesson_content_cbf112541acc$;
    v_old_question_text TEXT := $learne_topic_six_old_question_text_0afeb7626a84$Which stall is open from 12:00?$learne_topic_six_old_question_text_0afeb7626a84$;
    v_new_question_text TEXT := $learne_topic_six_new_question_text_3f1583c90549$Which stall opens at 12:00?$learne_topic_six_new_question_text_3f1583c90549$;
    v_correct_answer TEXT := $learne_topic_six_answer_8db041523441$The bread stall$learne_topic_six_answer_8db041523441$;
    v_knowledge_point TEXT := $learne_topic_six_knowledge_point_3fc66f122764$fair-stall-details$learne_topic_six_knowledge_point_3fc66f122764$;
    v_explanation TEXT := $learne_topic_six_explanation_a91b6d136832$The bread stall is open from 12:00 to 15:00. This is the stall with that start time.$learne_topic_six_explanation_a91b6d136832$;
    v_teacher_id BIGINT;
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

    SELECT count(*) INTO v_match_count
    FROM users u
    JOIN courses c ON c.teacher_id=u.id
    JOIN course_revisions cr ON cr.course_id=c.id
    WHERE c.id=v_course_id AND u.email=v_teacher_email
      AND u.role='TEACHER' AND u.is_active AND NOT u.is_locked
      AND c.name='A2 Reading: Everyday English' AND c.type='READING' AND c.level='A2'
      AND c.status='DRAFT' AND c.published_at IS NULL
      AND cr.id=v_revision_id AND cr.teacher_id=u.id AND cr.name=c.name
      AND cr.type='READING' AND cr.level='A2' AND cr.status='DRAFT'
      AND cr.published_at IS NULL
      AND cr.revision_number=(
          SELECT max(latest.revision_number)
          FROM course_revisions latest WHERE latest.course_id=c.id
      );
    IF v_match_count <> 1 THEN
        RAISE EXCEPTION 'Target teacher, course, or latest draft revision identity mismatch';
    END IF;
    SELECT id INTO v_teacher_id FROM users WHERE email=v_teacher_email
      AND role='TEACHER' AND is_active AND NOT is_locked;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Target teacher changed during correction preflight';
    END IF;

    SELECT count(*) INTO v_match_count
    FROM topics t
    JOIN topic_revisions tr ON tr.source_topic_id=t.id
    WHERE t.id=v_topic_id AND tr.id=v_topic_revision_id
      AND t.course_id=v_course_id AND tr.revision_id=v_revision_id
      AND t.name='Food, Menus, and Recipes' AND tr.name=t.name
      AND t.order_index=6 AND tr.order_index=6
      AND tr.description IS NOT DISTINCT FROM t.description;
    IF v_match_count <> 1 THEN
        RAISE EXCEPTION 'Topic 6 source and revision identity mismatch';
    END IF;
    PERFORM 1 FROM topics t WHERE t.id=v_topic_id FOR UPDATE;
    PERFORM 1 FROM topic_revisions tr WHERE tr.id=v_topic_revision_id FOR UPDATE;

    SELECT count(*) INTO v_match_count
    FROM lessons l
    JOIN lesson_revisions lr ON lr.source_lesson_id=l.id
    WHERE l.id=v_lesson_id AND lr.id=v_lesson_revision_id
      AND l.topic_id=v_topic_id AND lr.topic_revision_id=v_topic_revision_id
      AND l.teacher_id=v_teacher_id AND lr.teacher_id=v_teacher_id
      AND l.title=v_lesson_title AND lr.title=l.title
      AND l.order_index=3 AND lr.order_index=3
      AND l.content=v_lesson_content AND lr.content=l.content;
    IF v_match_count <> 1 THEN
        RAISE EXCEPTION 'Food fair source and revision identity mismatch';
    END IF;
    PERFORM 1 FROM lessons l WHERE l.id=v_lesson_id FOR UPDATE;
    PERFORM 1 FROM lesson_revisions lr WHERE lr.id=v_lesson_revision_id FOR UPDATE;

    SELECT count(*) INTO v_match_count
    FROM questions q
    JOIN question_revisions qr ON qr.source_question_id=q.id
    WHERE q.id=v_question_id AND qr.id=v_question_revision_id
      AND q.lesson_id=v_lesson_id AND qr.lesson_revision_id=v_lesson_revision_id
      AND q.teacher_id=v_teacher_id AND qr.teacher_id=v_teacher_id
      AND q.order_index=7 AND qr.order_index=7
      AND q.type='MULTIPLE_CHOICE' AND qr.type=q.type AND q.status='DRAFT'
      AND q.question_text=v_old_question_text AND qr.question_text=v_old_question_text
      AND q.correct_answer=v_correct_answer AND qr.correct_answer=q.correct_answer
      AND q.knowledge_point=v_knowledge_point AND qr.knowledge_point=q.knowledge_point
      AND q.explanation=v_explanation AND qr.explanation=q.explanation
      AND q.difficulty='A2' AND qr.difficulty=q.difficulty;
    IF v_match_count <> 1 THEN
        RAISE EXCEPTION 'Noon-stall question source and revision are not in the expected original state';
    END IF;
    IF (
        SELECT count(*) FROM question_options qo
        WHERE qo.question_id=v_question_id AND qo.is_active
    ) <> 4 OR (
        SELECT count(*) FROM question_options qo
        WHERE qo.question_id=v_question_id AND qo.is_active AND qo.is_correct
    ) <> 1 THEN
        RAISE EXCEPTION 'Noon-stall question options are not in the expected keyed state';
    END IF;
    PERFORM 1 FROM questions q WHERE q.id=v_question_id FOR UPDATE;
    PERFORM 1 FROM question_revisions qr WHERE qr.id=v_question_revision_id FOR UPDATE;

    UPDATE questions
    SET question_text=v_new_question_text
    WHERE id=v_question_id AND lesson_id=v_lesson_id
      AND question_text=v_old_question_text;
    GET DIAGNOSTICS v_updated_count = ROW_COUNT;
    IF v_updated_count <> 1 THEN
        RAISE EXCEPTION 'Expected exactly one source question to update';
    END IF;
    UPDATE question_revisions
    SET question_text=v_new_question_text
    WHERE id=v_question_revision_id AND lesson_revision_id=v_lesson_revision_id
      AND source_question_id=v_question_id AND question_text=v_old_question_text;
    GET DIAGNOSTICS v_updated_count = ROW_COUNT;
    IF v_updated_count <> 1 THEN
        RAISE EXCEPTION 'Expected exactly one question revision to update';
    END IF;
END $a2_reading_topic_six_question_correction$;
COMMIT;
