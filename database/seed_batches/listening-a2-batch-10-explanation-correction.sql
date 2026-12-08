BEGIN;
DO $listening_a2_topic_ten_explanation_correction$
DECLARE
    v_course_id BIGINT := 240;
    v_revision_id BIGINT := 41;
    v_topic_id BIGINT;
    v_topic_revision_id BIGINT;
    v_rows INTEGER;
BEGIN
    IF current_database() <> 'learne' THEN
        RAISE EXCEPTION 'unexpected database';
    END IF;
    PERFORM 1 FROM courses WHERE id=v_course_id FOR UPDATE;
    SELECT t.id, tr.id
    INTO v_topic_id, v_topic_revision_id
    FROM topics t
    JOIN topic_revisions tr ON tr.source_topic_id=t.id AND tr.revision_id=v_revision_id
    WHERE t.course_id=v_course_id
      AND t.name='Food Shopping and Groceries'
      AND t.order_index=10
      AND tr.order_index=10;
    IF v_topic_id IS NULL OR v_topic_revision_id IS NULL THEN
        RAISE EXCEPTION 'exact Topic 10/revision identity mismatch';
    END IF;
    IF (
        SELECT count(*)
        FROM questions q
        JOIN lessons l ON l.id=q.lesson_id
        WHERE l.topic_id=v_topic_id
          AND l.title='Choosing package sizes'
          AND (
              (q.question_text='How much milk is in the small carton?' AND q.explanation='Julia says the small carton has one liter.') OR
              (q.question_text='How much milk is in the other carton?' AND q.explanation='Julia says they also have a two-liter carton.') OR
              (q.question_text='Where is the smaller cereal packet?' AND q.explanation='Julia says the 250-gram packet is on the lower shelf.') OR
              (q.question_text='How many apples are in one bag?' AND q.explanation='Julia says there are six apples in the bag.')
          )
    ) <> 4 THEN
        RAISE EXCEPTION 'expected exactly four Topic 10 source explanations before correction';
    END IF;
    IF (
        SELECT count(*)
        FROM question_revisions qr
        JOIN questions q ON q.id=qr.source_question_id
        JOIN lessons l ON l.id=q.lesson_id
        JOIN lesson_revisions lr ON lr.id=qr.lesson_revision_id
            AND lr.source_lesson_id=l.id
            AND lr.topic_revision_id=v_topic_revision_id
        WHERE l.topic_id=v_topic_id
          AND l.title='Choosing package sizes'
          AND (
              (q.question_text='How much milk is in the small carton?' AND qr.explanation='Julia says the small carton has one liter.') OR
              (q.question_text='How much milk is in the other carton?' AND qr.explanation='Julia says they also have a two-liter carton.') OR
              (q.question_text='Where is the smaller cereal packet?' AND qr.explanation='Julia says the 250-gram packet is on the lower shelf.') OR
              (q.question_text='How many apples are in one bag?' AND qr.explanation='Julia says there are six apples in the bag.')
          )
    ) <> 4 THEN
        RAISE EXCEPTION 'expected exactly four Topic 10 revision explanations before correction';
    END IF;
    UPDATE questions q
    SET explanation=CASE q.question_text
        WHEN 'How much milk is in the small carton?' THEN 'Noah says the small carton has one liter.'
        WHEN 'How much milk is in the other carton?' THEN 'Noah says they also have a two-liter carton.'
        WHEN 'Where is the smaller cereal packet?' THEN 'Noah says the 250-gram packet is on the lower shelf.'
        WHEN 'How many apples are in one bag?' THEN 'Noah says there are six apples in the bag.'
    END
    FROM lessons l
    WHERE q.lesson_id=l.id
      AND l.topic_id=v_topic_id
      AND l.title='Choosing package sizes'
      AND q.explanation LIKE 'Julia says%'
      AND q.question_text IN (
          'How much milk is in the small carton?',
          'How much milk is in the other carton?',
          'Where is the smaller cereal packet?',
          'How many apples are in one bag?'
      );
    GET DIAGNOSTICS v_rows = ROW_COUNT;
    IF v_rows <> 4 THEN
        RAISE EXCEPTION 'expected four corrected Topic 10 source explanations, got %', v_rows;
    END IF;
    UPDATE question_revisions qr
    SET explanation=CASE qr.question_text
        WHEN 'How much milk is in the small carton?' THEN 'Noah says the small carton has one liter.'
        WHEN 'How much milk is in the other carton?' THEN 'Noah says they also have a two-liter carton.'
        WHEN 'Where is the smaller cereal packet?' THEN 'Noah says the 250-gram packet is on the lower shelf.'
        WHEN 'How many apples are in one bag?' THEN 'Noah says there are six apples in the bag.'
    END
    FROM questions q
    JOIN lessons l ON l.id=q.lesson_id
    JOIN lesson_revisions lr ON lr.source_lesson_id=l.id
        AND lr.topic_revision_id=v_topic_revision_id
    WHERE qr.source_question_id=q.id
      AND qr.lesson_revision_id=lr.id
      AND l.topic_id=v_topic_id
      AND l.title='Choosing package sizes'
      AND qr.explanation LIKE 'Julia says%'
      AND qr.question_text IN (
          'How much milk is in the small carton?',
          'How much milk is in the other carton?',
          'Where is the smaller cereal packet?',
          'How many apples are in one bag?'
      );
    GET DIAGNOSTICS v_rows = ROW_COUNT;
    IF v_rows <> 4 THEN
        RAISE EXCEPTION 'expected four corrected Topic 10 revision explanations, got %', v_rows;
    END IF;
END $listening_a2_topic_ten_explanation_correction$;
COMMIT;
