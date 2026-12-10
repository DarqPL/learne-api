import copy
import hashlib
import json
import sys
from pathlib import Path

import pytest


SCRIPTS = Path(__file__).resolve().parent
sys.path.insert(0, str(SCRIPTS))
BATCH_PATH = SCRIPTS.parent / "database" / "reading_batches" / "a2-reading-topic-3.json"
CORRECTION_SQL_PATH = (
    SCRIPTS.parent / "database" / "reading_batches" / "a2-reading-topic-3-correction.sql"
)
CORRECTION_REVIEW_PATH = (
    SCRIPTS.parent / "database" / "reading_batches" / "a2-reading-topic-3-correction-review.json"
)

try:
    import build_a2_reading_topic_3 as builder
except ModuleNotFoundError:
    builder = None


def load_batch():
    return json.loads(BATCH_PATH.read_text(encoding="utf-8"))


def get_builder():
    assert builder is not None, "topic-3 reading builder has not been implemented"
    return builder


def test_validator_accepts_the_topic_three_batch():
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
                {"evidenceExcerpt": "not in the timetable"}
            ),
            "evidence",
        ),
        (
            lambda data: data["lessons"][0]["readingText"].replace(
                "Day | Class | Start time | Room",
                "Day | Start time | Class | Room",
            ),
            "table header",
        ),
    ],
)
def test_validator_rejects_identity_order_future_fields_and_bad_table_evidence(change, message):
    batch = copy.deepcopy(load_batch())
    result = change(batch)
    if isinstance(result, str):
        batch["lessons"][0]["readingText"] = result

    with pytest.raises(ValueError, match=message):
        get_builder().validate_reading_batch(batch)


def test_validator_rejects_an_unsupported_answer_even_when_explanation_repeats_it():
    batch = copy.deepcopy(load_batch())
    question = batch["lessons"][0]["questions"][0]
    correct_option = next(option for option in question["options"] if option["isCorrect"])
    correct_option["text"] = "At the airport"
    question["correctAnswer"] = "At the airport"
    question["explanation"] += " The answer is at the airport."

    with pytest.raises(ValueError, match="answer is not supported by its schedule"):
        get_builder().validate_reading_batch(batch)


def test_validator_rejects_duplicate_table_keys():
    batch = copy.deepcopy(load_batch())
    lesson = batch["lessons"][0]
    lesson["readingText"] = lesson["readingText"].replace(
        "Tuesday | Art | 09:30 | Room 2",
        "Monday | Art | 09:30 | Room 2",
    )

    with pytest.raises(ValueError, match="table row keys must be unique"):
        get_builder().validate_reading_batch(batch)


def test_sql_renderer_requires_positive_integer_verified_ids():
    batch = load_batch()
    renderer = get_builder().render_reading_topic_sql

    for course_id, revision_id in [(0, 900002), (-1, 900002), ("900001", 900002), (True, 900002)]:
        with pytest.raises(ValueError, match="positive integer"):
            renderer(batch, course_id, revision_id)


def test_sql_is_deterministic_and_appends_only_topic_three_after_topics_one_and_two():
    batch = load_batch()
    render = get_builder().render_reading_topic_sql
    sql = render(batch, course_id=900001, revision_id=900002)

    assert sql == render(batch, course_id=900001, revision_id=900002)
    assert "-- Target course_id=900001, revision_id=900002" in sql
    assert "doan.thu.trang@learne.local" in sql
    assert "role = 'TEACHER' AND is_active AND NOT is_locked" in sql
    assert "FOR SHARE" in sql
    assert "FOR UPDATE" in sql
    assert "c.id=v_course_id" in sql
    assert "cr.id=v_revision_id" in sql
    assert "c.type='READING' AND c.level='A2' AND c.status='DRAFT'" in sql
    assert "cr.type='READING' AND cr.level='A2' AND cr.status='DRAFT'" in sql
    assert "Everyday Messages and Emails" in sql
    assert "Signs and Public Notices" in sql
    assert "Timetables and Schedules" in sql
    assert "topic_one_count" in sql
    assert "topic_two_count" in sql
    assert "topic three must be absent" in sql.casefold()
    assert "order_index BETWEEN 4 AND 10" in sql
    assert "VALUES(v_course_id,v_payload->>'topicName',NULL,3)" in sql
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
    assert '"topicOrder":3' in sql
    assert all(lesson["title"] in sql for lesson in batch["lessons"])
    assert all(" | " not in lesson["readingText"] or lesson["readingText"].splitlines()[2] in sql for lesson in batch["lessons"])
    assert "Timetables and Schedules topic 3" in sql
    assert "topic 4" not in sql.casefold()


def test_renderer_rejects_a_batch_with_a_different_teacher_or_topic():
    render = get_builder().render_reading_topic_sql
    batch = copy.deepcopy(load_batch())
    batch["course"]["teacherEmail"] = "other@learne.local"

    with pytest.raises(ValueError, match="course identity"):
        render(batch, course_id=900001, revision_id=900002)


def test_review_artifact_records_exact_digests_counts_evidence_and_pending_approval():
    batch = load_batch()
    batch_bytes = BATCH_PATH.read_bytes()
    sql = get_builder().render_reading_topic_sql(batch, course_id=900001, revision_id=900002)
    artifact = get_builder().build_review_artifact(batch, sql, batch_bytes=batch_bytes)

    assert artifact["approvalStatus"] == "PENDING"
    assert artifact["approvalRequired"] is True
    assert artifact["target"]["courseId"] == 900001
    assert artifact["target"]["revisionId"] == 900002
    assert artifact["target"]["topicOrder"] == 3
    assert artifact["counts"] == {"lessonCount": 4, "questionCount": 40, "optionCount": 160}
    assert artifact["batchSha256"] == hashlib.sha256(batch_bytes).hexdigest()
    assert artifact["sqlSha256"] == hashlib.sha256(sql.encode("utf-8")).hexdigest()
    assert artifact["tests"]["status"] == "PENDING"
    assert sum(item["evidenceExcerptCount"] for item in artifact["scheduleEvidence"]) == 40
    assert all(" | " in item["evidence"][0]["excerpt"] for item in artifact["scheduleEvidence"])


def test_review_artifact_rejects_sql_rendered_from_a_different_batch():
    batch = load_batch()
    changed_batch = copy.deepcopy(batch)
    changed_batch["lessons"][0]["questions"][0]["options"][1]["text"] = "Ask for a timetable"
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
    changed_batch["lessons"][0]["readingText"] += "\nThe room is open."
    assert not is_current(approved, changed_batch, sql)
    assert not is_current(approved, batch, sql + "-- changed\n")


def test_correction_sql_is_guarded_and_updates_only_the_question_and_snapshot():
    sql = CORRECTION_SQL_PATH.read_text(encoding="utf-8")

    assert sql.startswith("-- Review-only correction")
    assert sql.rstrip().endswith("COMMIT;")
    assert "FOR UPDATE" in sql
    assert "question_id=57094" in sql
    assert "question_revision_id=8743" in sql
    assert "Which time is earlier: the Wednesday Science start or the Thursday Music start?" in sql
    assert "According to the usual timetable, which starts earlier: Wednesday Science or Thursday Music?" in sql
    assert "UPDATE questions" in sql
    assert "UPDATE question_revisions" in sql
    assert sql.count("UPDATE ") == 2
    assert "correct_answer='10:00'" in sql


def test_correction_review_binds_applied_sql_and_batch_to_both_applications():
    batch_bytes = BATCH_PATH.read_bytes()
    sql_bytes = CORRECTION_SQL_PATH.read_bytes()
    review = json.loads(CORRECTION_REVIEW_PATH.read_text(encoding="utf-8"))

    assert review["status"] == "APPLIED_DEV"
    assert review["approvalRequired"] is True
    assert review["approvalStatus"] == "APPROVED"
    assert review["batchSha256"] == hashlib.sha256(batch_bytes).hexdigest()
    assert review["sqlSha256"] == hashlib.sha256(sql_bytes).hexdigest()
    assert review["originalApplication"]["status"] == "APPLIED"
    assert review["originalApplication"]["approvalStatus"] == "APPROVED"
    assert review["originalApplication"]["topicId"] == 1651
    assert review["originalApplication"]["topicRevisionId"] == 286
    assert review["application"]["status"] == "APPLIED"
    assert review["application"]["sourceQuestionId"] == 57094
    assert review["application"]["questionRevisionId"] == 8743


def test_cli_writes_review_only_files_and_does_not_connect_to_a_database(tmp_path, capsys):
    sql_path = tmp_path / "topic-3.sql"
    review_path = tmp_path / "topic-3-review.json"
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
