-- Review-only correction for the Wednesday Science comparison question.
-- Apply only after explicit approval of this exact SQL digest.
-- Target course_id=241, revision_id=43, topic_id=1651, topic_revision_id=286
-- Target lesson_id=5047, lesson_revision_id=874, question_id=57094, question_revision_id=8743
BEGIN;
DO $a2_reading_topic_three_correction$
DECLARE
    v_updated_rows INTEGER;
BEGIN
    PERFORM 1
    FROM courses c
    WHERE c.id=241 AND c.name='A2 Reading: Everyday English'
      AND c.type='READING' AND c.level='A2' AND c.status='DRAFT'
      AND c.published_at IS NULL
    FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Target draft course changed before question correction';
    END IF;

    PERFORM 1
    FROM course_revisions cr
    WHERE cr.id=43 AND cr.course_id=241 AND cr.status='DRAFT'
      AND cr.published_at IS NULL
      AND cr.revision_number=(
          SELECT max(latest.revision_number)
          FROM course_revisions latest
          WHERE latest.course_id=241
      )
    FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Target latest draft revision changed before question correction';
    END IF;

    PERFORM 1
    FROM topics t
    WHERE t.id=1651 AND t.course_id=241
      AND t.name='Timetables and Schedules' AND t.order_index=3
    FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Target topic changed before question correction';
    END IF;

    PERFORM 1
    FROM topic_revisions tr
    WHERE tr.id=286 AND tr.revision_id=43 AND tr.source_topic_id=1651
      AND tr.name='Timetables and Schedules' AND tr.order_index=3
    FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Target topic revision changed before question correction';
    END IF;

    PERFORM 1
    FROM lessons l
    WHERE l.id=5047 AND l.topic_id=1651 AND l.title='A Weekly Class Timetable'
      AND l.order_index=1 AND l.status='DRAFT'
    FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Target source lesson changed before question correction';
    END IF;

    PERFORM 1
    FROM lesson_revisions lr
    WHERE lr.id=874 AND lr.topic_revision_id=286 AND lr.source_lesson_id=5047
      AND lr.title='A Weekly Class Timetable' AND lr.order_index=1
    FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Target lesson revision changed before question correction';
    END IF;

    PERFORM 1
    FROM questions q
    WHERE q.id=57094 AND q.lesson_id=5047 AND q.order_index=5
      AND q.type='MULTIPLE_CHOICE' AND q.status='DRAFT'
      AND q.question_text='Which time is earlier: the Wednesday Science start or the Thursday Music start?'
      AND q.explanation='The rows show Wednesday Science at 10:00 and Thursday Music at 10:30. Wednesday Science starts earlier.'
      AND q.correct_answer='10:00' AND q.knowledge_point='comparing-entries'
    FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Target source question no longer matches the reviewed correction';
    END IF;

    PERFORM 1
    FROM question_revisions qr
    WHERE qr.id=8743 AND qr.lesson_revision_id=874 AND qr.source_question_id=57094
      AND qr.order_index=5
      AND qr.question_text='Which time is earlier: the Wednesday Science start or the Thursday Music start?'
      AND qr.explanation='The rows show Wednesday Science at 10:00 and Thursday Music at 10:30. Wednesday Science starts earlier.'
      AND qr.correct_answer='10:00' AND qr.knowledge_point='comparing-entries'
    FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Target question revision no longer matches the reviewed correction';
    END IF;

    UPDATE questions
    SET question_text='According to the usual timetable, which starts earlier: Wednesday Science or Thursday Music?',
        explanation='The usual timetable lists Wednesday Science at 10:00 and Thursday Music at 10:30, so Wednesday Science starts earlier on the usual timetable.'
    WHERE id=57094 AND question_text='Which time is earlier: the Wednesday Science start or the Thursday Music start?'
      AND explanation='The rows show Wednesday Science at 10:00 and Thursday Music at 10:30. Wednesday Science starts earlier.'
      AND correct_answer='10:00' AND knowledge_point='comparing-entries';
    GET DIAGNOSTICS v_updated_rows = ROW_COUNT;
    IF v_updated_rows <> 1 THEN
        RAISE EXCEPTION 'Expected to correct exactly one source question; updated %', v_updated_rows;
    END IF;

    UPDATE question_revisions
    SET question_text='According to the usual timetable, which starts earlier: Wednesday Science or Thursday Music?',
        explanation='The usual timetable lists Wednesday Science at 10:00 and Thursday Music at 10:30, so Wednesday Science starts earlier on the usual timetable.'
    WHERE id=8743 AND question_text='Which time is earlier: the Wednesday Science start or the Thursday Music start?'
      AND explanation='The rows show Wednesday Science at 10:00 and Thursday Music at 10:30. Wednesday Science starts earlier.'
      AND correct_answer='10:00' AND knowledge_point='comparing-entries';
    GET DIAGNOSTICS v_updated_rows = ROW_COUNT;
    IF v_updated_rows <> 1 THEN
        RAISE EXCEPTION 'Expected to correct exactly one question revision; updated %', v_updated_rows;
    END IF;
END $a2_reading_topic_three_correction$;
COMMIT;
