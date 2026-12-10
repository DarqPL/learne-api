import argparse
import hashlib
import json
import re
from pathlib import Path


SCRIPT_DIR = Path(__file__).resolve().parent
DEFAULT_BATCH_PATH = SCRIPT_DIR.parent / "database" / "reading_batches" / "a2-reading-topic-6.json"
DEFAULT_SQL_PATH = SCRIPT_DIR.parent / "database" / "reading_batches" / "a2-reading-topic-6-append.sql"
DEFAULT_REVIEW_PATH = SCRIPT_DIR.parent / "database" / "reading_batches" / "a2-reading-topic-6-review.json"

EXPECTED_COURSE = {
    "name": "A2 Reading: Everyday English",
    "teacherEmail": "doan.thu.trang@learne.local",
    "skill": "READING",
    "level": "A2",
}
EXPECTED_TOPIC = {
    "topicId": "food-menus-recipes",
    "topicName": "Food, Menus, and Recipes",
    "topicOrder": 6,
}
EXPECTED_LESSONS = [
    ("cafe-menu", "A Café Menu", "cafe-menu"),
    ("simple-recipe-card", "A Simple Recipe Card", "simple-recipe-card"),
    ("food-fair-information-sheet", "A Food Fair Information Sheet", "food-fair-information-sheet"),
    (
        "lunch-message-dietary-preferences",
        "A Lunch Message with Dietary Preferences",
        "lunch-message-dietary-preferences",
    ),
]
WORD_PATTERN = re.compile(r"\b[\w'-]+\b")
TEXT_UNIT_PATTERN = re.compile(r"[.!?]+|\n+")
NUMBER_PATTERN = re.compile(r"\d+(?:\.\d+)?")
UNSAFE_FOOD_PATTERN = re.compile(
    r"\b(?:allerg(?:y|ies|ic)|medical|nutrition|vitamin|temperature|degrees|"
    r"cook(?:ing)?|boil|fry|bake|oven|knife|burn|raw)\b|hot oil|safe to eat",
    re.IGNORECASE,
)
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


def _validate_food_text(reading_text):
    _require(
        isinstance(reading_text, str) and reading_text.strip(),
        "food reading text must not be empty",
    )
    _require(
        reading_text.casefold().startswith("fictional practice"),
        "each food text must be clearly fictional",
    )
    words = WORD_PATTERN.findall(reading_text)
    _require(40 <= len(words) <= 100, "food text must contain 40-100 words")
    units = [unit for unit in TEXT_UNIT_PATTERN.split(reading_text) if unit.strip()]
    _require(3 <= len(units) <= 12, "food text must contain 3-12 short lines or sentences")
    _require(
        all(len(WORD_PATTERN.findall(unit)) <= 20 for unit in units),
        "food text lines and sentences must be short",
    )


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
        {key: data.get(key) for key in EXPECTED_TOPIC} == EXPECTED_TOPIC,
        "topic identity/order does not match topic 6",
    )
    lessons = data.get("lessons")
    _require(
        isinstance(lessons, list) and len(lessons) == len(EXPECTED_LESSONS),
        "batch must contain exactly four lessons",
    )

    all_text = json.dumps(data, ensure_ascii=False)
    _require(
        UNSAFE_FOOD_PATTERN.search(all_text) is None,
        "batch must not contain medical, nutrition, allergy-safety, or hazardous-preparation claims",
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
            "lesson situation or order does not match topic 6",
        )
        passage = lesson["readingText"]
        _validate_food_text(passage)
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
                "text evidence excerpt must occur exactly once in the food text",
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
            _require(answer_words & passage_words, "answer is not supported by its food text")
            answer_numbers = set(NUMBER_PATTERN.findall(answer))
            evidence_numbers = set(NUMBER_PATTERN.findall(evidence))
            _require(
                answer_numbers <= evidence_numbers,
                "numeric answer is not supported by its text evidence",
            )

        _require(
            len(correct_positions) >= 3,
            "correct answers must not follow one option-position pattern",
        )

    recipe = lessons[1]
    steps = re.findall(r"^Step (\d+): (.+)$", recipe["readingText"], re.MULTILINE)
    _require(
        [int(number) for number, _ in steps] == [1, 2, 3, 4],
        "recipe steps must be numbered consecutively from one to four",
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
        _require(
            type(value) is int and value > 0,
            "course and revision IDs must be positive integer values",
        )

    payload = json.dumps(batch, ensure_ascii=False, separators=(",", ":"))
    payload_sql = _dollar_quote(payload, "a2_reading_topic_six_payload")
    return f"""-- Review-only append for Food, Menus, and Recipes topic 6; apply only after explicit approval.
-- Target course_id={course_id}, revision_id={revision_id}
BEGIN;
DO $a2_reading_topic_six$
DECLARE
    v_course_id BIGINT := {course_id};
    v_revision_id BIGINT := {revision_id};
    v_teacher_id BIGINT;
    v_teacher_count INTEGER;
    v_source_topic_count INTEGER;
    v_revision_topic_count INTEGER;
    v_topic_match_count INTEGER;
    v_topic_six_count INTEGER;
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
    IF v_source_topic_count <> 5 THEN
        RAISE EXCEPTION 'Topics 1 to 5 must be the only existing source topics';
    END IF;
    IF EXISTS (
        WITH expected_topics(order_index,name) AS (
            VALUES
                (1,'Everyday Messages and Emails'),
                (2,'Signs and Public Notices'),
                (3,'Timetables and Schedules'),
                (4,'Invitations and Social Plans'),
                (5,'Shopping and Product Information')
        )
        SELECT 1 FROM expected_topics e
        WHERE NOT EXISTS (
            SELECT 1 FROM topics t
            WHERE t.course_id=v_course_id AND t.order_index=e.order_index AND t.name=e.name
        )
    ) THEN
        RAISE EXCEPTION 'Topic 1 to 5 source identities do not match';
    END IF;

    PERFORM 1 FROM topic_revisions tr
    WHERE tr.revision_id=v_revision_id
    ORDER BY tr.order_index
    FOR SHARE;
    SELECT count(*) INTO v_revision_topic_count
    FROM topic_revisions tr WHERE tr.revision_id=v_revision_id;
    IF v_revision_topic_count <> 5 THEN
        RAISE EXCEPTION 'The target revision must contain only Topics 1 to 5 before append';
    END IF;
    WITH expected_topics(order_index,name) AS (
        VALUES
            (1,'Everyday Messages and Emails'),
            (2,'Signs and Public Notices'),
            (3,'Timetables and Schedules'),
            (4,'Invitations and Social Plans'),
            (5,'Shopping and Product Information')
    )
    SELECT count(*) INTO v_topic_match_count
    FROM expected_topics e
    JOIN topics t ON t.course_id=v_course_id AND t.order_index=e.order_index AND t.name=e.name
    JOIN topic_revisions tr ON tr.revision_id=v_revision_id AND tr.source_topic_id=t.id
      AND tr.name=t.name AND tr.order_index=t.order_index
      AND tr.description IS NOT DISTINCT FROM t.description;
    IF v_topic_match_count <> 5 THEN
        RAISE EXCEPTION 'Topics 1 to 5 revision snapshots do not match their source rows';
    END IF;

    SELECT count(*) INTO v_topic_six_count
    FROM topics t WHERE t.course_id=v_course_id AND t.order_index=6;
    IF v_topic_six_count <> 0 OR EXISTS (
        SELECT 1 FROM topic_revisions tr
        JOIN course_revisions cr ON cr.id=tr.revision_id
        WHERE cr.course_id=v_course_id AND tr.order_index=6
    ) THEN
        RAISE EXCEPTION 'Topic six must be absent from source rows and all revision snapshots';
    END IF;
    IF EXISTS (
        SELECT 1 FROM topics t
        WHERE t.course_id=v_course_id AND t.order_index BETWEEN 7 AND 10
    ) OR EXISTS (
        SELECT 1 FROM topic_revisions tr
        JOIN course_revisions cr ON cr.id=tr.revision_id
        WHERE cr.course_id=v_course_id AND tr.order_index BETWEEN 7 AND 10
    ) THEN
        RAISE EXCEPTION 'Future topic rows or snapshots must be absent';
    END IF;
    IF (v_payload->>'topicOrder')::integer <> 6 THEN
        RAISE EXCEPTION 'Only topic order 6 can be appended by this script';
    END IF;

    INSERT INTO topics(course_id,name,description,order_index)
    VALUES(v_course_id,v_payload->>'topicName',NULL,6)
    RETURNING id INTO v_topic_id;
    INSERT INTO topic_revisions(revision_id,source_topic_id,name,description,order_index)
    VALUES(v_revision_id,v_topic_id,v_payload->>'topicName',NULL,6)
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
END $a2_reading_topic_six$;
COMMIT;
"""


def _food_fair_noon_question(batch):
    validate_reading_batch(batch)
    lesson = next(
        item for item in batch["lessons"]
        if item["lessonId"] == "food-fair-information-sheet"
    )
    questions = [
        item for item in lesson["questions"]
        if item["knowledgePoint"] == "fair-stall-details"
        and "The bread stall is open from 12:00 to 15:00." in item["evidenceExcerpt"]
    ]
    _require(len(questions) == 1, "batch must contain one noon bread-stall question")
    question = questions[0]
    _require(
        question["questionText"] == "Which stall opens at 12:00?"
        and question["correctAnswer"] == "The bread stall",
        "noon bread-stall question must ask for the opening time",
    )
    return lesson, question


def render_food_fair_question_correction_sql(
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
    lesson, question = _food_fair_noon_question(batch)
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
        _require(
            type(value) is int and value > 0,
            "correction target IDs must be positive integer values",
        )

    old_question_text = "Which stall is open from 12:00?"
    teacher_email_sql = _dollar_quote(batch["course"]["teacherEmail"], "topic_six_teacher_email")
    lesson_title_sql = _dollar_quote(lesson["title"], "topic_six_lesson_title")
    lesson_content_sql = _dollar_quote(lesson["readingText"], "topic_six_lesson_content")
    old_question_text_sql = _dollar_quote(old_question_text, "topic_six_old_question_text")
    new_question_text_sql = _dollar_quote(question["questionText"], "topic_six_new_question_text")
    answer_sql = _dollar_quote(question["correctAnswer"], "topic_six_answer")
    knowledge_point_sql = _dollar_quote(question["knowledgePoint"], "topic_six_knowledge_point")
    explanation_sql = _dollar_quote(question["explanation"], "topic_six_explanation")
    (
        course_id,
        revision_id,
        topic_id,
        topic_revision_id,
        lesson_id,
        lesson_revision_id,
        question_id,
        question_revision_id,
    ) = target_ids

    return f"""-- Review-only correction for the Topic 6 food-fair opening-time question; apply only after explicit approval.
-- Target course_id={course_id}, revision_id={revision_id}, topic_id={topic_id}, topic_revision_id={topic_revision_id}, lesson_id={lesson_id}, lesson_revision_id={lesson_revision_id}, question_id={question_id}, question_revision_id={question_revision_id}
BEGIN;
DO $a2_reading_topic_six_question_correction$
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
    v_lesson_content TEXT := {lesson_content_sql};
    v_old_question_text TEXT := {old_question_text_sql};
    v_new_question_text TEXT := {new_question_text_sql};
    v_correct_answer TEXT := {answer_sql};
    v_knowledge_point TEXT := {knowledge_point_sql};
    v_explanation TEXT := {explanation_sql};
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
"""


def build_food_fair_question_correction_review_artifact(
    batch,
    sql,
    course_id,
    revision_id,
    topic_id,
    topic_revision_id,
    lesson_id,
    lesson_revision_id,
    question_id,
    question_revision_id,
    previous_batch_sha256,
    previous_sql_sha256,
    batch_bytes=None,
):
    lesson, question = _food_fair_noon_question(batch)
    expected_sql = render_food_fair_question_correction_sql(
        batch,
        course_id,
        revision_id,
        topic_id,
        topic_revision_id,
        lesson_id,
        lesson_revision_id,
        question_id,
        question_revision_id,
    )
    _require(sql == expected_sql, "correction SQL does not match the batch and target IDs")
    for digest in (previous_batch_sha256, previous_sql_sha256):
        _require(
            isinstance(digest, str) and re.fullmatch(r"[0-9a-f]{64}", digest) is not None,
            "previous application digests must be lowercase SHA-256 values",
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

    return {
        "formatVersion": 1,
        "status": "REVIEW_ONLY",
        "approvalRequired": True,
        "approvalStatus": "PENDING",
        "target": {
            "courseId": course_id,
            "revisionId": revision_id,
            "topicId": topic_id,
            "topicRevisionId": topic_revision_id,
            "lessonId": lesson_id,
            "lessonRevisionId": lesson_revision_id,
            "questionId": question_id,
            "questionRevisionId": question_revision_id,
        },
        "previousApplication": {
            "status": "APPLIED",
            "batchSha256": previous_batch_sha256,
            "sqlSha256": previous_sql_sha256,
        },
        "change": {
            "lessonId": lesson["lessonId"],
            "beforeQuestionText": "Which stall is open from 12:00?",
            "beforeEvidence": question["evidenceExcerpt"],
            "afterQuestionText": question["questionText"],
            "afterEvidence": question["evidenceExcerpt"],
            "correctAnswer": question["correctAnswer"],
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


def _sha256(value):
    return hashlib.sha256(value).hexdigest()


def build_review_artifact(batch, sql, batch_bytes=None):
    validate_reading_batch(batch)
    _require(isinstance(sql, str) and sql.strip(), "rendered SQL must not be empty")
    target_match = re.search(
        r"^-- Target course_id=(\d+), revision_id=(\d+)$",
        sql,
        re.MULTILINE,
    )
    _require(target_match is not None, "rendered SQL must include target course and revision IDs")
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
                        "excerpt": question["evidenceExcerpt"],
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
        description="Build review-only SQL and approval metadata for A2 Reading topic 6."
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
