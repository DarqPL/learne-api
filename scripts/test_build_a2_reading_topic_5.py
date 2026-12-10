import copy
import hashlib
import json
import sys
from pathlib import Path

import pytest


SCRIPTS = Path(__file__).resolve().parent
sys.path.insert(0, str(SCRIPTS))
BATCH_PATH = SCRIPTS.parent / "database" / "reading_batches" / "a2-reading-topic-5.json"

try:
    import build_a2_reading_topic_5 as builder
except ModuleNotFoundError:
    builder = None


def load_batch():
    return json.loads(BATCH_PATH.read_text(encoding="utf-8"))


def get_builder():
    assert builder is not None, "topic-5 reading builder has not been implemented"
    return builder


def replace_correct_option(question, answer):
    correct_option = next(option for option in question["options"] if option["isCorrect"])
    correct_option["text"] = answer
    question["correctAnswer"] = answer


def test_validator_accepts_the_topic_five_batch():
    batch = load_batch()

    assert get_builder().validate_reading_batch(batch) == batch


@pytest.mark.parametrize(
    ("change", "message"),
    [
        (lambda data: data["course"].update({"teacherEmail": "other@learne.local"}), "course identity"),
        (lambda data: data.update({"topicOrder": 4}), "topic identity/order"),
        (lambda data: data.update({"futureTopics": []}), "unexpected batch fields"),
        (
            lambda data: data["lessons"][0]["questions"][0].update(
                {"evidenceExcerpt": "not on the label"}
            ),
            "evidence",
        ),
    ],
)
def test_validator_rejects_wrong_identity_future_fields_and_unsupported_content(change, message):
    batch = copy.deepcopy(load_batch())
    change(batch)

    with pytest.raises(ValueError, match=message):
        get_builder().validate_reading_batch(batch)


def test_validator_rejects_an_unsupported_numeric_answer_even_when_key_and_explanation_match():
    batch = copy.deepcopy(load_batch())
    question = batch["lessons"][0]["questions"][2]
    replace_correct_option(question, "275 ml")
    question["explanation"] += " The bottle contains 275 ml."

    with pytest.raises(ValueError, match="answer is not supported by its text evidence"):
        get_builder().validate_reading_batch(batch)


def test_validator_rejects_a_dimension_value_that_belongs_to_another_measurement():
    batch = copy.deepcopy(load_batch())
    question = next(
        question for question in batch["lessons"][2]["questions"] if "How high" in question["questionText"]
    )
    correct_option = next(option for option in question["options"] if option["isCorrect"])
    width_distractor = next(option for option in question["options"] if option["text"] == "10 cm")
    correct_option["text"] = "10 cm"
    width_distractor["text"] = "22 cm"
    question["correctAnswer"] = "10 cm"
    question["explanation"] += " The height is 10 cm."

    with pytest.raises(ValueError, match="height answer does not match the stated dimension"):
        get_builder().validate_reading_batch(batch)


def test_validator_rejects_a_price_comparison_that_selects_the_more_expensive_item():
    batch = copy.deepcopy(load_batch())
    question = next(
        question
        for question in batch["lessons"][1]["questions"]
        if question["knowledgePoint"] == "price-comparison"
    )
    correct_option = next(option for option in question["options"] if option["isCorrect"])
    blue_distractor = next(option for option in question["options"] if option["text"] == "The blue mug")
    correct_option["text"] = "The blue mug"
    blue_distractor["text"] = "The green mug"
    question["correctAnswer"] = "The blue mug"
    question["explanation"] += " The blue mug costs less."

    with pytest.raises(ValueError, match="price comparison answer must identify the lower-priced item"):
        get_builder().validate_reading_batch(batch)


def test_sql_renderer_requires_positive_integer_verified_ids():
    render = get_builder().render_reading_topic_sql

    for course_id, revision_id in [(0, 900002), (-1, 900002), ("900001", 900002), (True, 900002)]:
        with pytest.raises(ValueError, match="positive integer"):
            render(load_batch(), course_id, revision_id)


def test_sql_is_deterministic_and_appends_only_topic_five_after_topics_one_to_four():
    batch = load_batch()
    render = get_builder().render_reading_topic_sql
    sql = render(batch, course_id=900001, revision_id=900002)

    assert sql == render(batch, course_id=900001, revision_id=900002)
    assert "-- Target course_id=900001, revision_id=900002" in sql
    assert "doan.thu.trang@learne.local" in sql
    assert "c.id=v_course_id" in sql
    assert "cr.id=v_revision_id" in sql
    assert "c.type='READING' AND c.level='A2' AND c.status='DRAFT'" in sql
    assert "cr.type='READING' AND cr.level='A2' AND cr.status='DRAFT'" in sql
    assert "Everyday Messages and Emails" in sql
    assert "Signs and Public Notices" in sql
    assert "Timetables and Schedules" in sql
    assert "Invitations and Social Plans" in sql
    assert "v_source_topic_count <> 4" in sql
    assert "v_revision_topic_count <> 4" in sql
    assert "topic five must be absent" in sql.casefold()
    assert "order_index BETWEEN 6 AND 10" in sql
    assert "VALUES(v_course_id,v_payload->>'topicName',NULL,5)" in sql
    assert sql.count("INSERT INTO topics(") == 1
    assert sql.count("INSERT INTO topic_revisions(") == 1
    for table in (
        "lessons",
        "lesson_revisions",
        "questions",
        "question_revisions",
        "question_options",
        "question_option_revisions",
    ):
        assert f"INSERT INTO {table}(" in sql
    assert "INSERT INTO courses(" not in sql
    assert "INSERT INTO course_revisions(" not in sql
    assert "UPDATE " not in sql
    assert "DELETE " not in sql
    assert sql.count("v_lesson->>'readingText'") == 2
    assert sql.count("v_question->>'questionText'") == 2
    assert sql.count("v_option->>'text'") == 2
    assert '"topicOrder":5' in sql
    assert all(lesson["title"] in sql for lesson in batch["lessons"])
    assert "Shopping and Product Information topic 5" in sql
    assert "topic 6" not in sql.casefold()


def test_renderer_rejects_a_batch_with_a_different_teacher_or_topic():
    render = get_builder().render_reading_topic_sql
    batch = copy.deepcopy(load_batch())
    batch["course"]["teacherEmail"] = "other@learne.local"

    with pytest.raises(ValueError, match="course identity"):
        render(batch, course_id=900001, revision_id=900002)

    batch = copy.deepcopy(load_batch())
    batch["topicOrder"] = 4
    with pytest.raises(ValueError, match="topic identity/order"):
        render(batch, course_id=900001, revision_id=900002)


def test_review_artifact_records_exact_digests_counts_numeric_evidence_and_pending_approval():
    batch = load_batch()
    batch_bytes = BATCH_PATH.read_bytes()
    sql = get_builder().render_reading_topic_sql(batch, course_id=900001, revision_id=900002)
    artifact = get_builder().build_review_artifact(batch, sql, batch_bytes=batch_bytes)

    assert artifact["approvalStatus"] == "PENDING"
    assert artifact["approvalRequired"] is True
    assert artifact["target"]["courseId"] == 900001
    assert artifact["target"]["revisionId"] == 900002
    assert artifact["target"]["topicOrder"] == 5
    assert artifact["counts"] == {"lessonCount": 4, "questionCount": 40, "optionCount": 160}
    assert artifact["batchSha256"] == hashlib.sha256(batch_bytes).hexdigest()
    assert artifact["sqlSha256"] == hashlib.sha256(sql.encode("utf-8")).hexdigest()
    assert artifact["tests"]["status"] == "PENDING"
    assert sum(item["evidenceExcerptCount"] for item in artifact["productEvidence"]) == 40
    assert all(item["evidence"][0]["excerpt"] for item in artifact["productEvidence"])


def test_review_artifact_rejects_sql_rendered_from_a_different_batch():
    batch = load_batch()
    changed_batch = copy.deepcopy(batch)
    changed_batch["lessons"][0]["questions"][0]["options"][1]["text"] = "A different fruit"
    sql = get_builder().render_reading_topic_sql(changed_batch, course_id=900001, revision_id=900002)

    with pytest.raises(ValueError, match="SQL does not match the supplied batch and target IDs"):
        get_builder().build_review_artifact(batch, sql)


def test_changed_batch_or_sql_digest_invalidates_prior_approval():
    batch = load_batch()
    sql = get_builder().render_reading_topic_sql(batch, course_id=900001, revision_id=900002)
    approved = get_builder().build_review_artifact(batch, sql, batch_bytes=BATCH_PATH.read_bytes())
    approved["approvalStatus"] = "APPROVED"
    is_current = get_builder().approval_is_current

    assert is_current(approved, batch, sql, batch_bytes=BATCH_PATH.read_bytes())

    changed_batch = copy.deepcopy(batch)
    changed_batch["lessons"][0]["readingText"] += "\nA new product note."
    assert not is_current(approved, changed_batch, sql)
    assert not is_current(approved, batch, sql + "-- changed\n")


def test_cli_writes_review_only_files_and_does_not_connect_to_a_database(tmp_path, capsys):
    sql_path = tmp_path / "topic-5.sql"
    review_path = tmp_path / "topic-5-review.json"
    get_builder().main(
        [
            "--course-id",
            "900001",
            "--revision-id",
            "900002",
            "--batch",
            str(BATCH_PATH),
            "--sql-output",
            str(sql_path),
            "--review-output",
            str(review_path),
        ]
    )

    sql_bytes = sql_path.read_bytes()
    review = json.loads(review_path.read_text(encoding="utf-8"))
    assert review["approvalStatus"] == "PENDING"
    assert review["batchSha256"] == hashlib.sha256(BATCH_PATH.read_bytes()).hexdigest()
    assert review["sqlSha256"] == hashlib.sha256(sql_bytes).hexdigest()
    assert "No database connection was opened." in capsys.readouterr().out


def test_exchange_window_correction_is_guarded_and_digest_bound():
    batch = load_batch()
    render = get_builder().render_exchange_window_correction_sql
    sql = render(
        batch,
        course_id=900001,
        revision_id=900002,
        topic_id=900003,
        topic_revision_id=900004,
        lesson_id=900005,
        lesson_revision_id=900006,
        question_id=900007,
        question_revision_id=900008,
    )

    assert sql == render(
        batch,
        course_id=900001,
        revision_id=900002,
        topic_id=900003,
        topic_revision_id=900004,
        lesson_id=900005,
        lesson_revision_id=900006,
        question_id=900007,
        question_revision_id=900008,
    )
    assert "within 7 days." in sql
    assert "within 7 days of purchase." in sql
    assert "UPDATE lessons" in sql
    assert "UPDATE lesson_revisions" in sql
    assert "UPDATE questions" in sql
    assert "UPDATE question_revisions" in sql
    assert "INSERT INTO " not in sql
    assert "DELETE FROM " not in sql
    assert "900001" in sql and "900002" in sql
    assert "900003" in sql and "900004" in sql
    assert "900005" in sql and "900006" in sql
    assert "900007" in sql and "900008" in sql

    build_review = get_builder().build_exchange_window_correction_review_artifact
    review = build_review(batch, sql, batch_bytes=BATCH_PATH.read_bytes())
    assert review["approvalStatus"] == "PENDING"
    assert review["batchSha256"] == hashlib.sha256(BATCH_PATH.read_bytes()).hexdigest()
    assert review["sqlSha256"] == hashlib.sha256(sql.encode("utf-8")).hexdigest()
    assert review["change"]["beforeEvidence"].endswith("within 7 days.")
    assert review["change"]["afterEvidence"].endswith("within 7 days of purchase.")
    assert review["change"]["beforeExplanation"] == (
        "For an exchange, bring the receipt within 7 days. "
        "The notice gives an exchange period of 7 days."
    )

    review["approvalStatus"] = "APPROVED"
    is_current = get_builder().exchange_window_correction_approval_is_current
    assert is_current(review, batch, sql, batch_bytes=BATCH_PATH.read_bytes())
    assert not is_current(review, batch, sql + "-- changed\n", batch_bytes=BATCH_PATH.read_bytes())
