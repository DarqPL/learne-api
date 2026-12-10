import argparse
import hashlib
import json
import re
from decimal import Decimal
from pathlib import Path


SCRIPT_DIR = Path(__file__).resolve().parent
DEFAULT_BATCH_PATH = SCRIPT_DIR.parent / "database" / "reading_batches" / "a2-reading-topic-5.json"
DEFAULT_SQL_PATH = SCRIPT_DIR.parent / "database" / "reading_batches" / "a2-reading-topic-5-append.sql"
DEFAULT_REVIEW_PATH = SCRIPT_DIR.parent / "database" / "reading_batches" / "a2-reading-topic-5-review.json"

EXPECTED_COURSE = {
    "name": "A2 Reading: Everyday English",
    "teacherEmail": "doan.thu.trang@learne.local",
    "skill": "READING",
    "level": "A2",
}
EXPECTED_TOPIC = {
    "topicId": "shopping-product-information",
    "topicName": "Shopping and Product Information",
    "topicOrder": 5,
}
EXPECTED_LESSONS = [
    ("product-label", "A Product Label", "product-label"),
    ("small-shop-price-list", "A Small Shop Price List", "small-shop-price-list"),
    ("online-product-description", "An Online Product Description", "online-product-description"),
    ("return-exchange-notice", "A Return or Exchange Notice", "return-exchange-notice"),
]
WORD_PATTERN = re.compile(r"\b[\w'-]+\b")
TEXT_UNIT_PATTERN = re.compile(r"[.!?]+|\n+")
NUMBER_PATTERN = re.compile(r"\d+(?:\.\d+)?")
PRICE_LINE_PATTERN = re.compile(
    r"^\s*([^|\n]+?)\s*\|\s*[^|\n]+\|\s*\$(\d+(?:\.\d{2})?)\s*$",
    re.MULTILINE,
)
DIMENSION_PATTERN = re.compile(r"\b(\d+(?:\.\d+)?)\s*cm\s+(high|wide)\b", re.IGNORECASE)
ANSWER_STOP_WORDS = {
    "a", "an", "and", "are", "as", "at", "be", "because", "by", "can", "could",
    "did", "do", "does", "for", "from", "had", "has", "have", "he", "her", "here",
    "him", "his", "i", "if", "in", "is", "it", "its", "may", "me", "might", "must",
    "my", "no", "not", "of", "on", "or", "our", "she", "should", "so", "than", "that",
    "the", "their", "them", "there", "these", "they", "this", "those", "to", "us",
    "was", "we", "were", "what", "when", "where", "which", "who", "will", "with",
    "would", "you", "your",
}


def _require(condition, message):
    if not condition:
        raise ValueError(message)


def _content_words(text):
    return {
        token.casefold().strip("'")
        for token in WORD_PATTERN.findall(text)
        if token.casefold().strip("'") not in ANSWER_STOP_WORDS
    }


def _validate_product_text(reading_text):
    _require(
        isinstance(reading_text, str) and reading_text.strip(),
        "product information text must not be empty",
    )
    _require(
        reading_text.casefold().startswith("fictional practice"),
        "each product text must be clearly fictional",
    )
    words = WORD_PATTERN.findall(reading_text)
    _require(40 <= len(words) <= 100, "product text must contain 40-100 words")
    units = [unit for unit in TEXT_UNIT_PATTERN.split(reading_text) if unit.strip()]
    _require(3 <= len(units) <= 12, "product text must contain 3-12 short lines or sentences")
    _require(
        all(len(WORD_PATTERN.findall(unit)) <= 20 for unit in units),
        "product text lines and sentences must be short",
    )


def _validate_dimension_answer(question, evidence):
    question_text = question["questionText"].casefold()
    asked_dimension = None
    if "how high" in question_text:
        asked_dimension = "high"
    elif "how wide" in question_text:
        asked_dimension = "wide"
    if asked_dimension is None:
        return

    answer_match = re.search(r"\b(\d+(?:\.\d+)?)\s*cm\b", question["correctAnswer"], re.IGNORECASE)
    evidence_values = {
        value
        for value, dimension in DIMENSION_PATTERN.findall(evidence)
        if dimension.casefold() == asked_dimension
    }
    dimension_name = "height" if asked_dimension == "high" else "width"
    _require(
        answer_match is not None and answer_match.group(1) in evidence_values,
        f"{dimension_name} answer does not match the stated dimension",
    )


def _validate_price_comparison(question):
    listed_prices = [
        (item.strip(), Decimal(amount))
        for item, amount in PRICE_LINE_PATTERN.findall(question["evidenceExcerpt"])
    ]
    _require(len(listed_prices) >= 2, "price comparison must include at least two explicit prices")

    lowest_price = min(amount for _, amount in listed_prices)
    lowest_items = [item for item, amount in listed_prices if amount == lowest_price]
    _require(len(lowest_items) == 1, "price comparison must have one clearly lower-priced item")
    _require(
        _content_words(question["correctAnswer"]) == _content_words(lowest_items[0]),
        "price comparison answer must identify the lower-priced item",
    )


def validate_reading_batch(data):
    _require(isinstance(data, dict), "batch must be a JSON object")
    _require(
        set(data) == {"course", "topicId", "topicName", "topicOrder", "lessons"},
        "unexpected batch fields",
    )
    _require(data.get("course") == EXPECTED_COURSE, "course identity does not match the approved A2 Reading target")
    _require(
        {key: data.get(key) for key in EXPECTED_TOPIC} == EXPECTED_TOPIC,
        "topic identity/order does not match topic 5",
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
            and set(lesson) == {"lessonId", "title", "situation", "readingText", "questions"},
            "lesson fields do not match the reading batch contract",
        )
        _require(
            (lesson["lessonId"], lesson["title"], lesson["situation"]) == expected,
            "lesson situation or order does not match topic 5",
        )
        passage = lesson["readingText"]
        _validate_product_text(passage)
        passage_words = _content_words(passage)

        questions = lesson["questions"]
        _require(
            isinstance(questions, list) and len(questions) == 10,
            "each lesson must contain exactly ten questions",
        )
        correct_positions = set()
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
            _require(
                isinstance(question["knowledgePoint"], str) and question["knowledgePoint"].strip(),
                "knowledge point must not be empty",
            )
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
                if option["isCorrect"]:
                    correct_texts.append(option["text"])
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
                "text evidence excerpt must occur exactly once in the product text",
            )
            _require(
                isinstance(explanation, str) and explanation.strip() and evidence in explanation,
                "question explanation must include its text evidence excerpt",
            )
            answer_words = _content_words(answer)
            evidence_words = _content_words(evidence)
            _require(
                answer_words and answer_words <= evidence_words and answer_words <= _content_words(explanation),
                "answer is not supported by its text evidence",
            )
            _require(answer_words & passage_words, "answer is not supported by its product text")
            answer_numbers = set(NUMBER_PATTERN.findall(answer))
            evidence_numbers = set(NUMBER_PATTERN.findall(evidence))
            _require(
                answer_numbers <= evidence_numbers,
                "numeric answer is not supported by its text evidence",
            )
            _validate_dimension_answer(question, evidence)
            if question["knowledgePoint"] == "price-comparison":
                _validate_price_comparison(question)

        _require(
            len(correct_positions) >= 3,
            "correct answers must not follow one option-position pattern",
        )

    return data


def _dollar_quote(value, label):
    digest = hashlib.sha256(value.encode("utf-8")).hexdigest()[:12]
    tag = f"learne_{label}_{digest}"
    suffix = 2
    while f"${tag}$" in value:
        tag = f"learne_{label}_{digest}_{suffix}"
        suffix += 1
    return f"${tag}${value}${tag}$"


def render_reading_topic_sql(batch, course_id, revision_id):
    validate_reading_batch(batch)
    for value in (course_id, revision_id):
        _require(type(value) is int and value > 0, "course and revision IDs must be positive integer values")

    payload = json.dumps(batch, ensure_ascii=False, separators=(",", ":"))
    payload_sql = _dollar_quote(payload, "a2_reading_topic_five_payload")
    return f"""-- Review-only append for Shopping and Product Information topic 5; apply only after explicit approval.
-- Target course_id={course_id}, revision_id={revision_id}
BEGIN;
DO $a2_reading_topic_five$
DECLARE
    v_course_id BIGINT := {course_id};
    v_revision_id BIGINT := {revision_id};
    v_teacher_id BIGINT;
    v_teacher_count INTEGER;
    v_source_topic_count INTEGER;
    v_revision_topic_count INTEGER;
    v_topic_match_count INTEGER;
    v_topic_five_count INTEGER;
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
    IF v_source_topic_count <> 4 THEN
        RAISE EXCEPTION 'Topics 1 to 4 must be the only existing source topics';
    END IF;
    IF EXISTS (
        WITH expected_topics(order_index,name) AS (
            VALUES
                (1,'Everyday Messages and Emails'),
                (2,'Signs and Public Notices'),
                (3,'Timetables and Schedules'),
                (4,'Invitations and Social Plans')
        )
        SELECT 1 FROM expected_topics e
        WHERE NOT EXISTS (
            SELECT 1 FROM topics t
            WHERE t.course_id=v_course_id AND t.order_index=e.order_index AND t.name=e.name
        )
    ) THEN
        RAISE EXCEPTION 'Topic 1 to 4 source identities do not match';
    END IF;

    PERFORM 1 FROM topic_revisions tr
    WHERE tr.revision_id=v_revision_id
    ORDER BY tr.order_index
    FOR SHARE;
    SELECT count(*) INTO v_revision_topic_count
    FROM topic_revisions tr WHERE tr.revision_id=v_revision_id;
    IF v_revision_topic_count <> 4 THEN
        RAISE EXCEPTION 'The target revision must contain only Topics 1 to 4 before append';
    END IF;
    WITH expected_topics(order_index,name) AS (
        VALUES
            (1,'Everyday Messages and Emails'),
            (2,'Signs and Public Notices'),
            (3,'Timetables and Schedules'),
            (4,'Invitations and Social Plans')
    )
    SELECT count(*) INTO v_topic_match_count
    FROM expected_topics e
    JOIN topics t ON t.course_id=v_course_id AND t.order_index=e.order_index AND t.name=e.name
    JOIN topic_revisions tr ON tr.revision_id=v_revision_id AND tr.source_topic_id=t.id
      AND tr.name=t.name AND tr.order_index=t.order_index;
    IF v_topic_match_count <> 4 THEN
        RAISE EXCEPTION 'Topics 1 to 4 revision snapshots do not match their source rows';
    END IF;

    SELECT count(*) INTO v_topic_five_count
    FROM topics t WHERE t.course_id=v_course_id AND t.order_index=5;
    IF v_topic_five_count <> 0 OR EXISTS (
        SELECT 1 FROM topic_revisions tr
        JOIN course_revisions cr ON cr.id=tr.revision_id
        WHERE cr.course_id=v_course_id AND tr.order_index=5
    ) THEN
        RAISE EXCEPTION 'Topic five must be absent from source rows and all revision snapshots';
    END IF;
    IF EXISTS (
        SELECT 1 FROM topics t
        WHERE t.course_id=v_course_id AND t.order_index BETWEEN 6 AND 10
    ) OR EXISTS (
        SELECT 1 FROM topic_revisions tr
        JOIN course_revisions cr ON cr.id=tr.revision_id
        WHERE cr.course_id=v_course_id AND tr.order_index BETWEEN 6 AND 10
    ) THEN
        RAISE EXCEPTION 'Future topic rows or snapshots must be absent';
    END IF;
    IF (v_payload->>'topicOrder')::integer <> 5 THEN
        RAISE EXCEPTION 'Only topic order 5 can be appended by this script';
    END IF;

    INSERT INTO topics(course_id,name,description,order_index)
    VALUES(v_course_id,v_payload->>'topicName',NULL,5)
    RETURNING id INTO v_topic_id;
    INSERT INTO topic_revisions(revision_id,source_topic_id,name,description,order_index)
    VALUES(v_revision_id,v_topic_id,v_payload->>'topicName',NULL,5)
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
END $a2_reading_topic_five$;
COMMIT;
"""


def _exchange_window_texts(batch):
    validate_reading_batch(batch)
    lesson = next(item for item in batch["lessons"] if item["lessonId"] == "return-exchange-notice")
    questions = [
        item for item in lesson["questions"] if item["knowledgePoint"] == "exchange-window"
    ]
    _require(len(questions) == 1, "batch must contain one exchange-window question")
    question = questions[0]
    new_phrase = "within 7 days of purchase"
    old_phrase = "within 7 days"
    _require(question["correctAnswer"] == "7 days", "exchange-window answer must remain 7 days")
    values = (lesson["readingText"], question["evidenceExcerpt"], question["explanation"])
    _require(
        all(value.count(new_phrase) == 1 for value in values),
        "exchange-window correction text must contain one explicit purchase anchor",
    )
    old_values = tuple(value.replace(new_phrase, old_phrase, 1) for value in values)
    return lesson, question, old_values, values


def render_exchange_window_correction_sql(
    batch,
    course_id,
    revision_id,
    topic_id,
    topic_revision_id,
    lesson_id,
    lesson_revision_id,
    question_id,
    question_revision_id,
):
    lesson, question, old_values, new_values = _exchange_window_texts(batch)
    target_ids = (
        course_id,
        revision_id,
        topic_id,
        topic_revision_id,
        lesson_id,
        lesson_revision_id,
        question_id,
        question_revision_id,
    )
    for value in target_ids:
        _require(type(value) is int and value > 0, "correction target IDs must be positive integer values")

    old_content_sql = _dollar_quote(old_values[0], "topic_five_old_content")
    new_content_sql = _dollar_quote(new_values[0], "topic_five_new_content")
    old_explanation_sql = _dollar_quote(old_values[2], "topic_five_old_explanation")
    new_explanation_sql = _dollar_quote(new_values[2], "topic_five_new_explanation")
    teacher_email_sql = _dollar_quote(batch["course"]["teacherEmail"], "topic_five_teacher_email")
    lesson_title_sql = _dollar_quote(lesson["title"], "topic_five_lesson_title")
    question_text_sql = _dollar_quote(question["questionText"], "topic_five_question_text")
    course_id, revision_id, topic_id, topic_revision_id, lesson_id, lesson_revision_id, question_id, question_revision_id = target_ids

    return f"""-- Review-only correction for the Topic 5 exchange-window anchor; apply only after explicit approval.
-- Target course_id={course_id}, revision_id={revision_id}, topic_id={topic_id}, topic_revision_id={topic_revision_id}, lesson_id={lesson_id}, lesson_revision_id={lesson_revision_id}, question_id={question_id}, question_revision_id={question_revision_id}
BEGIN;
DO $a2_reading_topic_five_exchange_correction$
DECLARE
    v_course_id BIGINT := {course_id};
    v_revision_id BIGINT := {revision_id};
    v_topic_id BIGINT := {topic_id};
    v_topic_revision_id BIGINT := {topic_revision_id};
    v_lesson_id BIGINT := {lesson_id};
    v_lesson_revision_id BIGINT := {lesson_revision_id};
    v_question_id BIGINT := {question_id};
    v_question_revision_id BIGINT := {question_revision_id};
    v_teacher_email TEXT := {teacher_email_sql};
    v_lesson_title TEXT := {lesson_title_sql};
    v_question_text TEXT := {question_text_sql};
    v_old_content TEXT := {old_content_sql};
    v_new_content TEXT := {new_content_sql};
    v_old_explanation TEXT := {old_explanation_sql};
    v_new_explanation TEXT := {new_explanation_sql};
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
"""


def _sha256(value):
    return hashlib.sha256(value).hexdigest()


def build_review_artifact(batch, sql, batch_bytes=None):
    validate_reading_batch(batch)
    _require(isinstance(sql, str) and sql.strip(), "rendered SQL must not be empty")
    target_match = re.search(r"^-- Target course_id=(\d+), revision_id=(\d+)$", sql, re.MULTILINE)
    _require(target_match is not None, "rendered SQL must include target course and revision IDs")
    target_course_id, target_revision_id = (int(value) for value in target_match.groups())
    _require(
        sql == render_reading_topic_sql(batch, target_course_id, target_revision_id),
        "SQL does not match the supplied batch and target IDs",
    )

    if batch_bytes is None:
        digest_batch_bytes = json.dumps(
            batch, ensure_ascii=False, sort_keys=True, separators=(",", ":")
        ).encode("utf-8")
        batch_digest_input = "canonical-json-utf8"
    else:
        _require(isinstance(batch_bytes, bytes), "batch bytes must be bytes")
        _require(json.loads(batch_bytes) == batch, "batch bytes do not match the supplied batch data")
        digest_batch_bytes = batch_bytes
        batch_digest_input = "exact-file-bytes"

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
        "productEvidence": [
            {
                "lessonId": lesson["lessonId"],
                "title": lesson["title"],
                "wordCount": len(WORD_PATTERN.findall(lesson["readingText"])),
                "evidenceExcerptCount": len(lesson["questions"]),
                "evidence": [
                    {
                        "questionText": question["questionText"],
                        "knowledgePoint": question["knowledgePoint"],
                        "correctAnswer": question["correctAnswer"],
                        "excerpt": question["evidenceExcerpt"],
                        "numericValues": NUMBER_PATTERN.findall(question["evidenceExcerpt"]),
                    }
                    for question in lesson["questions"]
                ],
            }
            for lesson in batch["lessons"]
        ],
        "tests": {
            "command": "python -m pytest scripts -q",
            "status": "PENDING",
        },
        "digestInputs": {
            "batch": batch_digest_input,
            "sql": "exact-rendered-utf8",
        },
        "batchSha256": _sha256(digest_batch_bytes),
        "sqlSha256": _sha256(sql.encode("utf-8")),
    }


def build_exchange_window_correction_review_artifact(batch, sql, batch_bytes=None):
    lesson, question, old_values, new_values = _exchange_window_texts(batch)
    _require(isinstance(sql, str) and sql.strip(), "correction SQL must not be empty")
    target_match = re.search(
        r"^-- Target course_id=(\d+), revision_id=(\d+), topic_id=(\d+), "
        r"topic_revision_id=(\d+), lesson_id=(\d+), lesson_revision_id=(\d+), "
        r"question_id=(\d+), question_revision_id=(\d+)$",
        sql,
        re.MULTILINE,
    )
    _require(target_match is not None, "correction SQL must include all target row IDs")
    target_ids = tuple(int(value) for value in target_match.groups())
    _require(
        sql
        == render_exchange_window_correction_sql(
            batch,
            course_id=target_ids[0],
            revision_id=target_ids[1],
            topic_id=target_ids[2],
            topic_revision_id=target_ids[3],
            lesson_id=target_ids[4],
            lesson_revision_id=target_ids[5],
            question_id=target_ids[6],
            question_revision_id=target_ids[7],
        ),
        "correction SQL does not match the supplied batch and target IDs",
    )

    if batch_bytes is None:
        digest_batch_bytes = json.dumps(
            batch, ensure_ascii=False, sort_keys=True, separators=(",", ":")
        ).encode("utf-8")
        batch_digest_input = "canonical-json-utf8"
    else:
        _require(isinstance(batch_bytes, bytes), "batch bytes must be bytes")
        _require(json.loads(batch_bytes) == batch, "batch bytes do not match the supplied batch data")
        digest_batch_bytes = batch_bytes
        batch_digest_input = "exact-file-bytes"

    return {
        "formatVersion": 1,
        "status": "REVIEW_ONLY",
        "operation": "UPDATE_EXISTING",
        "approvalRequired": True,
        "approvalStatus": "PENDING",
        "target": {
            "courseId": target_ids[0],
            "revisionId": target_ids[1],
            "topicId": target_ids[2],
            "topicRevisionId": target_ids[3],
            "lessonId": target_ids[4],
            "lessonRevisionId": target_ids[5],
            "questionId": target_ids[6],
            "questionRevisionId": target_ids[7],
            "courseName": batch["course"]["name"],
            "teacherEmail": batch["course"]["teacherEmail"],
            "topicName": batch["topicName"],
            "topicOrder": batch["topicOrder"],
            "lessonTitle": lesson["title"],
            "questionText": question["questionText"],
        },
        "change": {
            "correctAnswer": question["correctAnswer"],
            "beforeReadingText": old_values[0],
            "afterReadingText": new_values[0],
            "beforeEvidence": old_values[1],
            "afterEvidence": new_values[1],
            "beforeExplanation": old_values[2],
            "afterExplanation": new_values[2],
        },
        "updatedRows": {
            "lessons": 1,
            "lessonRevisions": 1,
            "questions": 1,
            "questionRevisions": 1,
        },
        "tests": {
            "command": "python -m pytest scripts -q",
            "status": "PENDING",
        },
        "digestInputs": {
            "batch": batch_digest_input,
            "sql": "exact-rendered-utf8",
        },
        "batchSha256": _sha256(digest_batch_bytes),
        "sqlSha256": _sha256(sql.encode("utf-8")),
    }


def exchange_window_correction_approval_is_current(review, batch, sql, batch_bytes=None):
    if not isinstance(review, dict) or review.get("approvalStatus") != "APPROVED":
        return False
    try:
        current = build_exchange_window_correction_review_artifact(
            batch, sql, batch_bytes=batch_bytes
        )
    except (ValueError, json.JSONDecodeError):
        return False
    return (
        review.get("batchSha256") == current["batchSha256"]
        and review.get("sqlSha256") == current["sqlSha256"]
        and review.get("target") == current["target"]
    )


def approval_is_current(review, batch, sql, batch_bytes=None):
    if not isinstance(review, dict) or review.get("approvalStatus") != "APPROVED":
        return False
    try:
        current = build_review_artifact(batch, sql, batch_bytes=batch_bytes)
    except (ValueError, json.JSONDecodeError):
        return False
    return (
        review.get("batchSha256") == current["batchSha256"]
        and review.get("sqlSha256") == current["sqlSha256"]
        and review.get("target") == current["target"]
    )


def main(argv=None):
    parser = argparse.ArgumentParser(
        description="Build review-only SQL and approval metadata for A2 Reading topic 5."
    )
    parser.add_argument("--course-id", type=int, required=True, help="Preflight-verified dev course ID")
    parser.add_argument("--revision-id", type=int, required=True, help="Preflight-verified dev revision ID")
    parser.add_argument("--batch", type=Path, default=DEFAULT_BATCH_PATH)
    parser.add_argument("--sql-output", type=Path, default=DEFAULT_SQL_PATH)
    parser.add_argument("--review-output", type=Path, default=DEFAULT_REVIEW_PATH)
    args = parser.parse_args(argv)

    batch_bytes = args.batch.read_bytes()
    batch = json.loads(batch_bytes)
    validate_reading_batch(batch)
    sql = render_reading_topic_sql(batch, args.course_id, args.revision_id)
    review = build_review_artifact(batch, sql, batch_bytes=batch_bytes)

    args.sql_output.parent.mkdir(parents=True, exist_ok=True)
    args.review_output.parent.mkdir(parents=True, exist_ok=True)
    args.sql_output.write_bytes(sql.encode("utf-8"))
    args.review_output.write_text(
        json.dumps(review, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )
    print(f"Wrote review-only SQL to {args.sql_output}")
    print(f"Wrote pending-approval manifest to {args.review_output}")
    print("No database connection was opened.")


if __name__ == "__main__":
    main()
