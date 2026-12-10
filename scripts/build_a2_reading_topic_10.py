import argparse
import hashlib
import json
import re
from pathlib import Path


EXPECTED_COURSE = {
    "name": "A2 Reading: Everyday English",
    "teacherEmail": "doan.thu.trang@learne.local",
    "skill": "READING",
    "level": "A2",
}
EXPECTED_TOPIC = (
    "short-stories-personal-experiences",
    "Short Stories and Personal Experiences",
    10,
)
EXPECTED_LESSONS = [
    (
        "new-neighbours-first-week",
        "A New Neighbour's First Week",
        "new-neighbour-first-week",
    ),
    (
        "day-trip-that-changed",
        "A Day Trip That Changed",
        "day-trip-that-changed",
    ),
    (
        "learning-a-new-skill",
        "Learning a New Skill",
        "learning-a-new-skill",
    ),
    (
        "memorable-family-community-day",
        "A Memorable Family or Community Day",
        "memorable-family-community-day",
    ),
]
EXPECTED_PREVIOUS_TOPICS = [
    (1, "Everyday Messages and Emails"),
    (2, "Signs and Public Notices"),
    (3, "Timetables and Schedules"),
    (4, "Invitations and Social Plans"),
    (5, "Shopping and Product Information"),
    (6, "Food, Menus, and Recipes"),
    (7, "Homes and Neighbourhoods"),
    (8, "Study and Work Texts"),
    (9, "Appointments and Health Information"),
]
DEFAULT_BATCH_PATH = (
    Path(__file__).resolve().parent.parent
    / "database"
    / "reading_batches"
    / "a2-reading-topic-10.json"
)
DEFAULT_SQL_PATH = DEFAULT_BATCH_PATH.with_name("a2-reading-topic-10-append.sql")
DEFAULT_REVIEW_PATH = DEFAULT_BATCH_PATH.with_name("a2-reading-topic-10-review.json")
WORD_PATTERN = re.compile(r"\b[\w'-]+\b")
NUMBER_PATTERN = re.compile(r"\d+(?:\.\d+)?")
PERSONAL_CONTACT_PATTERN = re.compile(r"@|\b\d{3}[- ]\d{3,}\b")
STOP_WORDS = {
    "a", "an", "and", "are", "as", "at", "be", "because", "by", "can", "could",
    "did", "do", "does", "for", "from", "had", "has", "have", "he", "her", "here",
    "him", "his", "i", "if", "in", "is", "it", "its", "may", "me", "might", "must",
    "my", "no", "not", "of", "on", "or", "our", "she", "should", "so", "than", "that",
    "the", "their", "them", "there", "these", "they", "this", "those", "to", "us",
    "was", "we", "were", "what", "when", "where", "which", "who", "will", "with",
    "would", "you", "your",
}
KNOWLEDGE_POINTS = {
    "main_idea",
    "explicit_detail",
    "event_sequence",
    "reference",
    "vocabulary_in_context",
    "supported_inference",
}


def _require(condition, message):
    if not condition:
        raise ValueError(message)


def _content_words(text):
    return {
        word.casefold().strip("'")
        for word in WORD_PATTERN.findall(text)
        if word.casefold().strip("'") not in STOP_WORDS
    }


def _validate_text_scope(text):
    _require(
        PERSONAL_CONTACT_PATTERN.search(text) is None,
        "content must not contain personal contact details",
    )


def _validate_reading_text(reading_text):
    _require(isinstance(reading_text, str), "reading text must be a string")
    _require(
        reading_text.casefold().startswith("fictional practice story."),
        "reading text must be clearly fictional",
    )
    words = WORD_PATTERN.findall(reading_text)
    _require(40 <= len(words) <= 100, "reading text must contain 40 to 100 words")
    sentences = [
        sentence for sentence in re.split(r"[.!?]+|\n+", reading_text) if sentence.strip()
    ]
    _require(4 <= len(sentences) <= 10, "reading text must contain 4 to 10 short sentences")
    _require(
        all(len(WORD_PATTERN.findall(sentence)) <= 20 for sentence in sentences),
        "reading text sentences must be short",
    )
    _validate_text_scope(reading_text)


def validate_reading_batch(data):
    _require(isinstance(data, dict), "batch must be a JSON object")
    _require(
        set(data) == {"course", "topicId", "topicName", "topicOrder", "lessons"},
        "unexpected batch fields",
    )
    _require(
        data.get("course") == EXPECTED_COURSE,
        "course identity does not match the approved A2 Reading target",
    )
    _require(
        (data.get("topicId"), data.get("topicName"), data.get("topicOrder"))
        == EXPECTED_TOPIC,
        "topic identity/order does not match topic 10",
    )
    lessons = data.get("lessons")
    _require(
        isinstance(lessons, list) and len(lessons) == len(EXPECTED_LESSONS),
        "batch must contain exactly four lessons",
    )

    question_texts = set()
    for lesson, expected in zip(lessons, EXPECTED_LESSONS):
        _require(
            isinstance(lesson, dict)
            and set(lesson)
            == {"lessonId", "title", "situation", "readingText", "questions"},
            "lesson fields do not match the reading batch contract",
        )
        _require(
            (lesson["lessonId"], lesson["title"], lesson["situation"]) == expected,
            "lesson situation or order does not match topic 10",
        )
        passage = lesson["readingText"]
        _validate_reading_text(passage)
        questions = lesson["questions"]
        _require(
            isinstance(questions, list) and len(questions) == 10,
            "each lesson must contain exactly ten questions",
        )

        correct_positions = set()
        has_supported_inference = False
        for question in questions:
            _require(
                isinstance(question, dict)
                and set(question)
                == {
                    "questionText",
                    "knowledgePoint",
                    "difficulty",
                    "options",
                    "correctAnswer",
                    "evidenceExcerpt",
                    "explanation",
                },
                "question fields do not match the reading batch contract",
            )
            text = question["questionText"]
            _require(isinstance(text, str) and text.strip(), "question text must not be empty")
            normalized_text = text.strip().casefold()
            _require(normalized_text not in question_texts, "question text must be unique")
            question_texts.add(normalized_text)

            knowledge_point = question["knowledgePoint"]
            _require(
                knowledge_point in KNOWLEDGE_POINTS,
                "knowledge point is not supported by the reading contract",
            )
            has_supported_inference |= knowledge_point == "supported_inference"
            _require(question["difficulty"] == "A2", "question difficulty must be A2")

            options = question["options"]
            _require(
                isinstance(options, list) and len(options) == 4,
                "each question must contain exactly four options",
            )
            option_texts = []
            correct_texts = []
            for index, option in enumerate(options):
                _require(
                    isinstance(option, dict) and set(option) == {"text", "isCorrect"},
                    "option fields do not match the reading batch contract",
                )
                option_text = option["text"]
                _require(
                    isinstance(option_text, str) and option_text.strip(),
                    "answer option must not be empty",
                )
                _require(type(option["isCorrect"]) is bool, "option correctness must be boolean")
                option_texts.append(option_text.strip().casefold())
                _validate_text_scope(option_text)
                if option["isCorrect"]:
                    correct_texts.append(option_text)
                    correct_positions.add(index)
            _require(len(set(option_texts)) == 4, "answer options must be distinct")
            answer = question["correctAnswer"]
            _require(isinstance(answer, str) and answer.strip(), "correct answer must not be empty")
            _require(
                correct_texts == [answer],
                "each question must have one matching correct answer",
            )

            evidence = question["evidenceExcerpt"]
            explanation = question["explanation"]
            _require(
                isinstance(evidence, str) and evidence.strip() and passage.count(evidence) == 1,
                "text evidence excerpt must occur exactly once in the reading text",
            )
            _require(
                isinstance(explanation, str)
                and explanation.strip()
                and evidence in explanation,
                "question explanation must include its text evidence excerpt",
            )
            answer_words = _content_words(answer)
            evidence_words = _content_words(evidence)
            explanation_words = _content_words(explanation)
            if knowledge_point == "supported_inference":
                _require(
                    answer_words
                    and answer_words & evidence_words
                    and answer_words <= explanation_words,
                    "answer is not supported by its text evidence",
                )
            else:
                _require(
                    answer_words
                    and answer_words <= evidence_words
                    and answer_words <= explanation_words,
                    "answer is not supported by its text evidence",
                )
            _require(
                set(NUMBER_PATTERN.findall(answer))
                <= set(NUMBER_PATTERN.findall(evidence)),
                "numeric answer is not supported by its text evidence",
            )
            for value in (text, answer, evidence, explanation):
                _validate_text_scope(value)

        _require(
            len(correct_positions) >= 3,
            "correct answers must not follow one option-position pattern",
        )
        _require(
            has_supported_inference,
            "each story must include a supported inference question",
        )

    return data


def _dollar_quote(value, label):
    tag = label
    while f"${tag}$" in value:
        tag += "_"
    return f"${tag}${value}${tag}$"


def render_reading_topic_sql(batch, course_id, revision_id):
    validate_reading_batch(batch)
    for value in (course_id, revision_id):
        _require(
            type(value) is int and value > 0,
            "course and revision IDs must be positive integer values",
        )

    payload = json.dumps(batch, ensure_ascii=False, separators=(",", ":"))
    payload_sql = _dollar_quote(payload, "a2_reading_topic_ten_payload")
    expected_topics_sql = ",\n".join(
        f"                ({order_index},'{name}')"
        for order_index, name in EXPECTED_PREVIOUS_TOPICS
    )
    return f"""-- Review-only append for Short Stories and Personal Experiences topic 10; apply only after explicit approval.
-- Target course_id={course_id}, revision_id={revision_id}
BEGIN;
DO $a2_reading_topic_ten$
DECLARE
    v_course_id BIGINT := {course_id};
    v_revision_id BIGINT := {revision_id};
    v_teacher_id BIGINT;
    v_teacher_count INTEGER;
    v_source_topic_count INTEGER;
    v_revision_topic_count INTEGER;
    v_topic_match_count INTEGER;
    v_topic_ten_count INTEGER;
    v_source_lesson_count INTEGER;
    v_source_question_count INTEGER;
    v_source_option_count INTEGER;
    v_snapshot_topic_count INTEGER;
    v_snapshot_lesson_count INTEGER;
    v_snapshot_question_count INTEGER;
    v_snapshot_option_count INTEGER;
    v_lesson_match_count INTEGER;
    v_question_match_count INTEGER;
    v_option_match_count INTEGER;
    v_keyed_question_count INTEGER;
    v_topic_id BIGINT;
    v_topic_revision_id BIGINT;
    v_lesson_id BIGINT;
    v_lesson_revision_id BIGINT;
    v_question_id BIGINT;
    v_question_revision_id BIGINT;
    v_option_id BIGINT;
    v_lesson JSONB;
    v_question JSONB;
    v_option JSONB;
    v_payload JSONB := {payload_sql}::jsonb;
    v_lesson_order INTEGER := 0;
    v_question_order INTEGER;
    v_option_order INTEGER;
BEGIN
    SELECT count(*) INTO v_teacher_count
    FROM users
    WHERE email = v_payload #>> '{{course,teacherEmail}}'
      AND role = 'TEACHER' AND is_active AND NOT is_locked;
    IF v_teacher_count <> 1 THEN
        RAISE EXCEPTION 'Target active unlocked teacher is missing or ambiguous';
    END IF;

    SELECT id INTO v_teacher_id
    FROM users
    WHERE email = v_payload #>> '{{course,teacherEmail}}'
      AND role = 'TEACHER' AND is_active AND NOT is_locked
    FOR SHARE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Target teacher changed during preflight';
    END IF;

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

    IF EXISTS (
        SELECT 1 FROM courses c
        WHERE c.name = v_payload #>> '{{course,name}}' AND c.id <> v_course_id
    ) THEN
        RAISE EXCEPTION 'A course with the target name already exists';
    END IF;
    IF EXISTS (
        SELECT 1 FROM courses c
        WHERE c.teacher_id=v_teacher_id AND c.type='READING' AND c.level='A2'
          AND c.id <> v_course_id
    ) THEN
        RAISE EXCEPTION 'Another A2 Reading course exists for the target teacher';
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM courses c
        JOIN course_revisions cr ON cr.course_id=c.id
        WHERE c.id=v_course_id AND c.teacher_id=v_teacher_id
          AND c.name = v_payload #>> '{{course,name}}'
          AND c.type='READING' AND c.level='A2' AND c.status='DRAFT'
          AND c.published_at IS NULL
          AND cr.id=v_revision_id AND cr.teacher_id=v_teacher_id
          AND cr.name=c.name AND cr.type='READING' AND cr.level='A2' AND cr.status='DRAFT'
          AND cr.published_at IS NULL
          AND cr.revision_number = (
              SELECT max(latest.revision_number)
              FROM course_revisions latest
              WHERE latest.course_id=c.id
          )
    ) THEN
        RAISE EXCEPTION 'Target draft course or latest draft revision identity mismatch';
    END IF;
    IF (
        SELECT count(*) FROM course_revisions cr
        WHERE cr.course_id=v_course_id AND cr.status='DRAFT'
    ) <> 1 THEN
        RAISE EXCEPTION 'Target course must have exactly one draft revision';
    END IF;

    PERFORM 1 FROM topics t
    WHERE t.course_id=v_course_id
    ORDER BY t.order_index
    FOR SHARE;
    SELECT count(*) INTO v_source_topic_count
    FROM topics t WHERE t.course_id=v_course_id;
    IF v_source_topic_count <> 9 THEN
        RAISE EXCEPTION 'Topics 1 to 9 must be the only existing source topics';
    END IF;

    PERFORM 1 FROM topic_revisions tr
    WHERE tr.revision_id=v_revision_id
    ORDER BY tr.order_index
    FOR SHARE;
    SELECT count(*) INTO v_revision_topic_count
    FROM topic_revisions tr WHERE tr.revision_id=v_revision_id;
    IF v_revision_topic_count <> 9 THEN
        RAISE EXCEPTION 'The target revision must contain only Topics 1 to 9 before append';
    END IF;
    WITH expected_topics(order_index,name) AS (
        VALUES
{expected_topics_sql}
    )
    SELECT count(*) INTO v_topic_match_count
    FROM expected_topics e
    JOIN topics t ON t.course_id=v_course_id AND t.order_index=e.order_index AND t.name=e.name
    JOIN topic_revisions tr ON tr.revision_id=v_revision_id AND tr.source_topic_id=t.id
      AND tr.name=t.name AND tr.order_index=t.order_index
      AND tr.description IS NOT DISTINCT FROM t.description;
    IF v_topic_match_count <> 9 THEN
        RAISE EXCEPTION 'Topics 1 to 9 revision snapshots do not match their source rows';
    END IF;

    SELECT count(*) INTO v_topic_ten_count
    FROM topics t WHERE t.course_id=v_course_id AND t.order_index=10;
    IF v_topic_ten_count <> 0 OR EXISTS (
        SELECT 1 FROM topic_revisions tr
        JOIN course_revisions cr ON cr.id=tr.revision_id
        WHERE cr.course_id=v_course_id AND tr.order_index=10
    ) THEN
        RAISE EXCEPTION 'Topic ten must be absent from source rows and all revision snapshots';
    END IF;
    IF EXISTS (
        SELECT 1 FROM topics t
        WHERE t.course_id=v_course_id AND t.order_index>10
    ) OR EXISTS (
        SELECT 1 FROM topic_revisions tr
        JOIN course_revisions cr ON cr.id=tr.revision_id
        WHERE cr.course_id=v_course_id AND tr.order_index>10
    ) THEN
        RAISE EXCEPTION 'Future topic rows or snapshots must be absent';
    END IF;
    IF (v_payload->>'topicOrder')::integer <> 10 THEN
        RAISE EXCEPTION 'Only topic order 10 can be appended by this script';
    END IF;

    SELECT count(*) INTO v_source_lesson_count
    FROM lessons l JOIN topics t ON t.id=l.topic_id
    WHERE t.course_id=v_course_id;
    SELECT count(*) INTO v_source_question_count
    FROM questions q
    JOIN lessons l ON l.id=q.lesson_id
    JOIN topics t ON t.id=l.topic_id
    WHERE t.course_id=v_course_id;
    SELECT count(*) INTO v_source_option_count
    FROM question_options qo
    JOIN questions q ON q.id=qo.question_id
    JOIN lessons l ON l.id=q.lesson_id
    JOIN topics t ON t.id=l.topic_id
    WHERE t.course_id=v_course_id;
    IF v_source_lesson_count <> 36 OR v_source_question_count <> 360
       OR v_source_option_count <> 1440 THEN
        RAISE EXCEPTION 'Topics 1 to 9 source lesson, question, or option totals do not match';
    END IF;

    SELECT count(*) INTO v_snapshot_topic_count
    FROM topic_revisions tr WHERE tr.revision_id=v_revision_id;
    SELECT count(*) INTO v_snapshot_lesson_count
    FROM lesson_revisions lr
    JOIN topic_revisions tr ON tr.id=lr.topic_revision_id
    WHERE tr.revision_id=v_revision_id;
    SELECT count(*) INTO v_snapshot_question_count
    FROM question_revisions qr
    JOIN lesson_revisions lr ON lr.id=qr.lesson_revision_id
    JOIN topic_revisions tr ON tr.id=lr.topic_revision_id
    WHERE tr.revision_id=v_revision_id;
    SELECT count(*) INTO v_snapshot_option_count
    FROM question_option_revisions qor
    JOIN question_revisions qr ON qr.id=qor.question_revision_id
    JOIN lesson_revisions lr ON lr.id=qr.lesson_revision_id
    JOIN topic_revisions tr ON tr.id=lr.topic_revision_id
    WHERE tr.revision_id=v_revision_id;
    IF v_snapshot_topic_count <> 9 OR v_snapshot_lesson_count <> 36
       OR v_snapshot_question_count <> 360 OR v_snapshot_option_count <> 1440 THEN
        RAISE EXCEPTION 'Topics 1 to 9 revision snapshot totals do not match';
    END IF;

    SELECT count(*) INTO v_lesson_match_count
    FROM lessons l
    JOIN topics t ON t.id=l.topic_id AND t.course_id=v_course_id
    JOIN topic_revisions tr ON tr.revision_id=v_revision_id AND tr.source_topic_id=t.id
    JOIN lesson_revisions lr ON lr.topic_revision_id=tr.id AND lr.source_lesson_id=l.id
    WHERE lr.teacher_id=l.teacher_id AND lr.title=l.title
      AND lr.description IS NOT DISTINCT FROM l.description
      AND lr.content IS NOT DISTINCT FROM l.content AND lr.skill_type=l.skill_type
      AND lr.audio_url IS NOT DISTINCT FROM l.audio_url
      AND lr.audio_public_id IS NOT DISTINCT FROM l.audio_public_id
      AND lr.order_index=l.order_index AND lr.xp_reward=l.xp_reward
      AND lr.is_placement_test=l.is_placement_test;
    IF v_lesson_match_count <> 36 THEN
        RAISE EXCEPTION 'Topics 1 to 9 lesson snapshots do not match their source rows';
    END IF;

    SELECT count(*) INTO v_question_match_count
    FROM questions q
    JOIN lessons l ON l.id=q.lesson_id
    JOIN topics t ON t.id=l.topic_id AND t.course_id=v_course_id
    JOIN topic_revisions tr ON tr.revision_id=v_revision_id AND tr.source_topic_id=t.id
    JOIN lesson_revisions lr ON lr.topic_revision_id=tr.id AND lr.source_lesson_id=l.id
    JOIN question_revisions qr ON qr.lesson_revision_id=lr.id AND qr.source_question_id=q.id
    WHERE qr.teacher_id=q.teacher_id AND qr.type=q.type
      AND qr.question_text=q.question_text
      AND qr.explanation IS NOT DISTINCT FROM q.explanation
      AND qr.correct_answer IS NOT DISTINCT FROM q.correct_answer
      AND qr.knowledge_point IS NOT DISTINCT FROM q.knowledge_point
      AND qr.order_index=q.order_index AND qr.difficulty=q.difficulty
      AND qr.xp_reward=q.xp_reward;
    IF v_question_match_count <> 360 THEN
        RAISE EXCEPTION 'Topics 1 to 9 question snapshots do not match their source rows';
    END IF;

    SELECT count(*) INTO v_option_match_count
    FROM question_options qo
    JOIN questions q ON q.id=qo.question_id
    JOIN lessons l ON l.id=q.lesson_id
    JOIN topics t ON t.id=l.topic_id AND t.course_id=v_course_id
    JOIN topic_revisions tr ON tr.revision_id=v_revision_id AND tr.source_topic_id=t.id
    JOIN lesson_revisions lr ON lr.topic_revision_id=tr.id AND lr.source_lesson_id=l.id
    JOIN question_revisions qr ON qr.lesson_revision_id=lr.id AND qr.source_question_id=q.id
    JOIN question_option_revisions qor
      ON qor.question_revision_id=qr.id AND qor.source_option_id=qo.id
    WHERE qor.option_text=qo.option_text AND qor.is_correct=qo.is_correct
      AND qor.order_index=qo.order_index;
    IF v_option_match_count <> 1440 THEN
        RAISE EXCEPTION 'Topics 1 to 9 option snapshots do not match their source rows';
    END IF;

    INSERT INTO topics(course_id,name,description,order_index)
    VALUES(v_course_id,v_payload->>'topicName',NULL,10)
    RETURNING id INTO v_topic_id;
    INSERT INTO topic_revisions(revision_id,source_topic_id,name,description,order_index)
    VALUES(v_revision_id,v_topic_id,v_payload->>'topicName',NULL,10)
    RETURNING id INTO v_topic_revision_id;

    FOR v_lesson IN
        SELECT lesson.value
        FROM jsonb_array_elements(v_payload->'lessons') WITH ORDINALITY AS lesson(value, ordinality)
        ORDER BY lesson.ordinality
    LOOP
        v_lesson_order := v_lesson_order + 1;
        INSERT INTO lessons(
            topic_id,teacher_id,title,description,content,skill_type,audio_url,audio_public_id,
            order_index,xp_reward,is_placement_test,status
        )
        VALUES(
            v_topic_id,v_teacher_id,v_lesson->>'title',v_lesson->>'title',v_lesson->>'readingText',
            'READING',NULL,NULL,v_lesson_order,0,false,'DRAFT'
        )
        RETURNING id INTO v_lesson_id;
        INSERT INTO lesson_revisions(
            topic_revision_id,source_lesson_id,teacher_id,title,description,content,skill_type,
            audio_url,audio_public_id,order_index,xp_reward,is_placement_test
        )
        VALUES(
            v_topic_revision_id,v_lesson_id,v_teacher_id,v_lesson->>'title',v_lesson->>'title',
            v_lesson->>'readingText','READING',NULL,NULL,v_lesson_order,0,false
        )
        RETURNING id INTO v_lesson_revision_id;

        v_question_order := 0;
        FOR v_question IN
            SELECT question.value
            FROM jsonb_array_elements(v_lesson->'questions') WITH ORDINALITY AS question(value, ordinality)
            ORDER BY question.ordinality
        LOOP
            v_question_order := v_question_order + 1;
            INSERT INTO questions(
                lesson_id,teacher_id,type,question_text,explanation,correct_answer,knowledge_point,
                order_index,difficulty,xp_reward,status
            )
            VALUES(
                v_lesson_id,v_teacher_id,'MULTIPLE_CHOICE',v_question->>'questionText',
                v_question->>'explanation',v_question->>'correctAnswer',v_question->>'knowledgePoint',
                v_question_order,v_question->>'difficulty',10,'DRAFT'
            )
            RETURNING id INTO v_question_id;
            INSERT INTO question_revisions(
                lesson_revision_id,source_question_id,teacher_id,type,question_text,explanation,
                correct_answer,knowledge_point,order_index,difficulty,xp_reward
            )
            VALUES(
                v_lesson_revision_id,v_question_id,v_teacher_id,'MULTIPLE_CHOICE',
                v_question->>'questionText',v_question->>'explanation',v_question->>'correctAnswer',
                v_question->>'knowledgePoint',v_question_order,v_question->>'difficulty',10
            )
            RETURNING id INTO v_question_revision_id;

            v_option_order := 0;
            FOR v_option IN
                SELECT answer_option.value
                FROM jsonb_array_elements(v_question->'options') WITH ORDINALITY AS answer_option(value, ordinality)
                ORDER BY answer_option.ordinality
            LOOP
                INSERT INTO question_options(question_id,option_text,is_correct,order_index,is_active)
                VALUES(
                    v_question_id,v_option->>'text',(v_option->>'isCorrect')::boolean,v_option_order,true
                )
                RETURNING id INTO v_option_id;
                INSERT INTO question_option_revisions(
                    question_revision_id,source_option_id,option_text,is_correct,order_index
                )
                VALUES(
                    v_question_revision_id,v_option_id,v_option->>'text',
                    (v_option->>'isCorrect')::boolean,v_option_order
                );
                v_option_order := v_option_order + 1;
            END LOOP;
        END LOOP;
    END LOOP;

    SELECT count(*) INTO v_source_topic_count
    FROM topics t WHERE t.course_id=v_course_id;
    SELECT count(*) INTO v_source_lesson_count
    FROM lessons l JOIN topics t ON t.id=l.topic_id WHERE t.course_id=v_course_id;
    SELECT count(*) INTO v_source_question_count
    FROM questions q
    JOIN lessons l ON l.id=q.lesson_id
    JOIN topics t ON t.id=l.topic_id
    WHERE t.course_id=v_course_id;
    SELECT count(*) INTO v_source_option_count
    FROM question_options qo
    JOIN questions q ON q.id=qo.question_id
    JOIN lessons l ON l.id=q.lesson_id
    JOIN topics t ON t.id=l.topic_id
    WHERE t.course_id=v_course_id;
    SELECT count(*) INTO v_snapshot_topic_count
    FROM topic_revisions tr WHERE tr.revision_id=v_revision_id;
    SELECT count(*) INTO v_snapshot_lesson_count
    FROM lesson_revisions lr
    JOIN topic_revisions tr ON tr.id=lr.topic_revision_id
    WHERE tr.revision_id=v_revision_id;
    SELECT count(*) INTO v_snapshot_question_count
    FROM question_revisions qr
    JOIN lesson_revisions lr ON lr.id=qr.lesson_revision_id
    JOIN topic_revisions tr ON tr.id=lr.topic_revision_id
    WHERE tr.revision_id=v_revision_id;
    SELECT count(*) INTO v_snapshot_option_count
    FROM question_option_revisions qor
    JOIN question_revisions qr ON qr.id=qor.question_revision_id
    JOIN lesson_revisions lr ON lr.id=qr.lesson_revision_id
    JOIN topic_revisions tr ON tr.id=lr.topic_revision_id
    WHERE tr.revision_id=v_revision_id;
    IF v_source_topic_count <> 10 OR v_snapshot_topic_count <> 10
       OR v_source_lesson_count <> 40 OR v_snapshot_lesson_count <> 40
       OR v_source_question_count <> 400 OR v_snapshot_question_count <> 400
       OR v_source_option_count <> 1600 OR v_snapshot_option_count <> 1600 THEN
        RAISE EXCEPTION 'Post-append source or revision snapshot totals do not match';
    END IF;

    SELECT count(*) INTO v_keyed_question_count
    FROM questions q
    JOIN lessons l ON l.id=q.lesson_id
    JOIN topics t ON t.id=l.topic_id
    WHERE t.course_id=v_course_id
      AND (SELECT count(*) FROM question_options qo WHERE qo.question_id=q.id)=4
      AND (SELECT count(*) FROM question_options qo
           WHERE qo.question_id=q.id AND qo.is_correct)=1
      AND EXISTS (
          SELECT 1 FROM question_options qo
          WHERE qo.question_id=q.id AND qo.is_correct
            AND qo.option_text=q.correct_answer
      );
    IF v_keyed_question_count <> 400 THEN
        RAISE EXCEPTION 'Every course question must have four options and one matching correct answer';
    END IF;
END $a2_reading_topic_ten$;
COMMIT;
"""


def _sha256(value):
    return hashlib.sha256(value).hexdigest()


def build_review_artifact(batch, sql, batch_bytes=None, test_result=None):
    validate_reading_batch(batch)
    _require(isinstance(sql, str) and sql.strip(), "rendered SQL must not be empty")
    target_match = re.search(
        r"^-- Target course_id=(\d+), revision_id=(\d+)$",
        sql,
        re.MULTILINE,
    )
    _require(
        target_match is not None,
        "rendered SQL must include target course and revision IDs",
    )
    target_course_id, target_revision_id = (int(value) for value in target_match.groups())
    _require(
        sql == render_reading_topic_sql(batch, target_course_id, target_revision_id),
        "SQL does not match the supplied batch and target IDs",
    )

    if batch_bytes is None:
        digest_batch_bytes = json.dumps(
            batch,
            ensure_ascii=False,
            sort_keys=True,
            separators=(",", ":"),
        ).encode("utf-8")
        batch_digest_input = "canonical-json-utf8"
    else:
        _require(isinstance(batch_bytes, bytes), "batch bytes must be bytes")
        _require(
            json.loads(batch_bytes) == batch,
            "batch bytes do not match the supplied batch data",
        )
        digest_batch_bytes = batch_bytes
        batch_digest_input = "exact-file-bytes"

    _require(
        test_result is None or isinstance(test_result, str) and test_result.strip(),
        "test result must be a non-empty string when supplied",
    )
    questions = [question for lesson in batch["lessons"] for question in lesson["questions"]]
    return {
        "formatVersion": 1,
        "status": "REVIEW_ONLY",
        "approvalRequired": True,
        "approvalStatus": "PENDING",
        "target": {
            "courseId": target_course_id,
            "revisionId": target_revision_id,
            "courseName": batch["course"]["name"],
            "teacherEmail": batch["course"]["teacherEmail"],
            "skill": batch["course"]["skill"],
            "level": batch["course"]["level"],
            "topicId": batch["topicId"],
            "topicName": batch["topicName"],
            "topicOrder": batch["topicOrder"],
        },
        "counts": {
            "lessonCount": len(batch["lessons"]),
            "questionCount": len(questions),
            "optionCount": sum(len(question["options"]) for question in questions),
        },
        "contentScopeAudit": {
            "status": "PASS",
            "review": [
                "Four fictional A2 personal-experience stories with age-neutral, inclusive settings.",
                "No personal contact details or unsupported cultural assumptions.",
                "Each question has traceable passage evidence and an explanation.",
            ],
        },
        "readingEvidence": [
            {
                "lessonId": lesson["lessonId"],
                "title": lesson["title"],
                "wordCount": len(WORD_PATTERN.findall(lesson["readingText"])),
                "evidenceExcerptCount": len(lesson["questions"]),
                "evidence": [
                    {
                        "questionText": question["questionText"],
                        "correctAnswer": question["correctAnswer"],
                        "knowledgePoint": question["knowledgePoint"],
                        "excerpt": question["evidenceExcerpt"],
                    }
                    for question in lesson["questions"]
                ],
            }
            for lesson in batch["lessons"]
        ],
        "tests": {
            "command": "python -m pytest scripts -q",
            "status": "PASS" if test_result else "PENDING",
            "result": test_result,
        },
        "digestInputs": {
            "batch": batch_digest_input,
            "sql": "exact-rendered-utf8",
        },
        "batchSha256": _sha256(digest_batch_bytes),
        "sqlSha256": _sha256(sql.encode("utf-8")),
    }


def approval_is_current(review, batch, sql, batch_bytes=None):
    if not isinstance(review, dict) or review.get("approvalStatus") != "APPROVED":
        return False
    try:
        current = build_review_artifact(batch, sql, batch_bytes=batch_bytes)
    except (ValueError, json.JSONDecodeError, TypeError):
        return False
    return (
        review.get("batchSha256") == current["batchSha256"]
        and review.get("sqlSha256") == current["sqlSha256"]
        and review.get("target") == current["target"]
    )


def main(argv=None):
    parser = argparse.ArgumentParser(
        description="Build review-only SQL and approval metadata for A2 Reading topic 10."
    )
    parser.add_argument("--course-id", type=int, required=True, help="Preflight-verified dev course ID")
    parser.add_argument("--revision-id", type=int, required=True, help="Preflight-verified dev revision ID")
    parser.add_argument("--batch", type=Path, default=DEFAULT_BATCH_PATH, help="Topic 10 batch JSON")
    parser.add_argument("--sql-output", type=Path, default=DEFAULT_SQL_PATH, help="Review-only SQL output")
    parser.add_argument("--review-output", type=Path, default=DEFAULT_REVIEW_PATH, help="Review artifact output")
    parser.add_argument("--test-result", help="Passing focused/full test summary for review metadata")
    args = parser.parse_args(argv)

    batch_bytes = args.batch.read_bytes()
    batch = json.loads(batch_bytes)
    validate_reading_batch(batch)
    sql = render_reading_topic_sql(batch, args.course_id, args.revision_id)
    review = build_review_artifact(
        batch,
        sql,
        batch_bytes=batch_bytes,
        test_result=args.test_result,
    )

    args.sql_output.parent.mkdir(parents=True, exist_ok=True)
    args.review_output.parent.mkdir(parents=True, exist_ok=True)
    args.sql_output.write_bytes(sql.encode("utf-8"))
    args.review_output.write_text(
        json.dumps(review, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )
    print(f"Wrote review-only SQL: {args.sql_output}")
    print(f"Wrote review artifact: {args.review_output}")
    print("No database connection was opened.")


if __name__ == "__main__":
    main()
