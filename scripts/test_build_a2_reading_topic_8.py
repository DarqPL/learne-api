import copy
import hashlib
import json
import sys
from pathlib import Path

import pytest


SCRIPTS = Path(__file__).resolve().parent
sys.path.insert(0, str(SCRIPTS))
BATCH_PATH = SCRIPTS.parent / "database" / "reading_batches" / "a2-reading-topic-8.json"

try:
    import build_a2_reading_topic_8 as builder
except ModuleNotFoundError:
    builder = None


def load_batch():
    return json.loads(BATCH_PATH.read_text(encoding="utf-8"))


def get_builder():
    assert builder is not None, "topic-8 reading validator has not been implemented"
    return builder


def test_validator_accepts_the_topic_eight_batch():
    batch = load_batch()

    assert get_builder().validate_reading_batch(batch) == batch


@pytest.mark.parametrize(
    ("change", "message"),
    [
        (lambda data: data.update({"topicOrder": 7}), "topic identity/order"),
        (lambda data: data.update({"futureTopics": []}), "unexpected batch fields"),
        (
            lambda data: data["lessons"][0]["questions"][0].update(
                {"evidenceExcerpt": "not in the passage"}
            ),
            "evidence",
        ),
        (
            lambda data: data["lessons"][0]["questions"][0]["options"][1].update(
                {"text": data["lessons"][0]["questions"][0]["options"][0]["text"]}
            ),
            "answer options must be distinct",
        ),
        (
            lambda data: data["lessons"][0].update(
                {"readingText": data["lessons"][0]["readingText"] + "\nContact me at learner@example.test."}
            ),
            "personal contact details",
        ),
    ],
)
def test_validator_rejects_identity_shape_evidence_options_and_private_contact_details(
    change, message
):
    batch = copy.deepcopy(load_batch())
    change(batch)

    with pytest.raises(ValueError, match=message):
        get_builder().validate_reading_batch(batch)


def test_sql_renderer_requires_positive_integer_verified_ids():
    render = get_builder().render_reading_topic_sql

    for course_id, revision_id in [(0, 43), (-1, 43), ("241", 43), (True, 43)]:
        with pytest.raises(ValueError, match="positive integer"):
            render(load_batch(), course_id, revision_id)


def test_sql_is_deterministic_and_appends_only_topic_eight_after_topics_one_to_seven():
    batch = load_batch()
    render = get_builder().render_reading_topic_sql
    sql = render(batch, course_id=241, revision_id=43)

    assert sql == render(batch, course_id=241, revision_id=43)
    assert "-- Target course_id=241, revision_id=43" in sql
    assert "doan.thu.trang@learne.local" in sql
    assert "c.id=v_course_id" in sql
    assert "cr.id=v_revision_id" in sql
    assert "c.type='READING' AND c.level='A2' AND c.status='DRAFT'" in sql
    assert "cr.type='READING' AND cr.level='A2' AND cr.status='DRAFT'" in sql
    for topic_name in (
        "Everyday Messages and Emails",
        "Signs and Public Notices",
        "Timetables and Schedules",
        "Invitations and Social Plans",
        "Shopping and Product Information",
        "Food, Menus, and Recipes",
        "Homes and Neighbourhoods",
    ):
        assert topic_name in sql
    assert "v_source_topic_count <> 7" in sql
    assert "v_revision_topic_count <> 7" in sql
    assert "v_topic_match_count <> 7" in sql
    assert "topic eight must be absent" in sql.casefold()
    assert "order_index BETWEEN 9 AND 10" in sql
    assert "VALUES(v_course_id,v_payload->>'topicName',NULL,8)" in sql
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
    assert '"topicOrder":8' in sql
    assert all(lesson["title"] in sql for lesson in batch["lessons"])
    assert "topic 9" not in sql.casefold()
    assert "topic 10" not in sql.casefold()
    assert sql.count("v_lesson->>'readingText'") == 2
    assert sql.count("v_question->>'correctAnswer'") == 2


def test_renderer_rejects_a_batch_with_a_different_teacher_or_topic():
    render = get_builder().render_reading_topic_sql
    batch = copy.deepcopy(load_batch())
    batch["course"]["teacherEmail"] = "other@learne.local"

    with pytest.raises(ValueError, match="course identity"):
        render(batch, course_id=241, revision_id=43)

    batch = copy.deepcopy(load_batch())
    batch["topicOrder"] = 7
    with pytest.raises(ValueError, match="topic identity/order"):
        render(batch, course_id=241, revision_id=43)


def test_review_artifact_records_exact_digests_counts_evidence_and_pending_approval():
    batch = load_batch()
    batch_bytes = BATCH_PATH.read_bytes()
    render = get_builder().render_reading_topic_sql
    sql = render(batch, course_id=241, revision_id=43)
    artifact = get_builder().build_review_artifact(
        batch,
        sql,
        batch_bytes=batch_bytes,
        test_result="suite passed",
    )

    assert artifact["status"] == "REVIEW_ONLY"
    assert artifact["approvalStatus"] == "PENDING"
    assert artifact["approvalRequired"] is True
    assert artifact["target"]["courseId"] == 241
    assert artifact["target"]["revisionId"] == 43
    assert artifact["target"]["topicOrder"] == 8
    assert artifact["counts"] == {"lessonCount": 4, "questionCount": 40, "optionCount": 160}
    assert artifact["batchSha256"] == hashlib.sha256(batch_bytes).hexdigest()
    assert artifact["sqlSha256"] == hashlib.sha256(sql.encode("utf-8")).hexdigest()
    assert artifact["tests"] == {
        "command": "python -m pytest scripts -q",
        "status": "PASS",
        "result": "suite passed",
    }
    assert sum(item["evidenceExcerptCount"] for item in artifact["readingEvidence"]) == 40
    assert all(item["evidence"] for item in artifact["readingEvidence"])


def test_review_artifact_rejects_sql_rendered_from_a_different_batch():
    batch = load_batch()
    changed_batch = copy.deepcopy(batch)
    changed_batch["lessons"][0]["questions"][0]["options"][0]["text"] = "Different item"
    sql = get_builder().render_reading_topic_sql(changed_batch, course_id=241, revision_id=43)

    with pytest.raises(ValueError, match="SQL does not match the supplied batch and target IDs"):
        get_builder().build_review_artifact(batch, sql)


def test_changed_batch_or_sql_digest_invalidates_prior_approval():
    batch = load_batch()
    batch_bytes = BATCH_PATH.read_bytes()
    sql = get_builder().render_reading_topic_sql(batch, course_id=241, revision_id=43)
    approved = get_builder().build_review_artifact(
        batch,
        sql,
        batch_bytes=batch_bytes,
        test_result="suite passed",
    )
    approved["approvalStatus"] = "APPROVED"
    is_current = get_builder().approval_is_current

    assert is_current(approved, batch, sql, batch_bytes=batch_bytes)

    changed_batch = copy.deepcopy(batch)
    changed_batch["lessons"][0]["readingText"] += "\nA new notice."
    assert not is_current(approved, changed_batch, sql)
    assert not is_current(approved, batch, sql + "-- changed\n")


def test_cli_writes_review_only_files_without_connecting_to_a_database(tmp_path, capsys):
    sql_path = tmp_path / "topic-8.sql"
    review_path = tmp_path / "topic-8-review.json"
    get_builder().main(
        [
            "--course-id",
            "241",
            "--revision-id",
            "43",
            "--batch",
            str(BATCH_PATH),
            "--sql-output",
            str(sql_path),
            "--review-output",
            str(review_path),
            "--test-result",
            "suite passed",
        ]
    )

    sql_bytes = sql_path.read_bytes()
    review = json.loads(review_path.read_text(encoding="utf-8"))
    assert review["approvalStatus"] == "PENDING"
    assert review["batchSha256"] == hashlib.sha256(BATCH_PATH.read_bytes()).hexdigest()
    assert review["sqlSha256"] == hashlib.sha256(sql_bytes).hexdigest()
    assert review["tests"]["status"] == "PASS"
    assert "No database connection was opened." in capsys.readouterr().out
