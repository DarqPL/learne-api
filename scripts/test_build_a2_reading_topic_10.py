import copy
import hashlib
import json
import sys
from pathlib import Path

import pytest


SCRIPTS = Path(__file__).resolve().parent
sys.path.insert(0, str(SCRIPTS))
BATCH_PATH = (
    SCRIPTS.parent
    / "database"
    / "reading_batches"
    / "a2-reading-topic-10.json"
)

try:
    import build_a2_reading_topic_10 as builder
except ModuleNotFoundError:
    builder = None


def load_batch():
    return json.loads(BATCH_PATH.read_text(encoding="utf-8"))


def get_builder():
    assert builder is not None, "topic-10 reading builder has not been implemented"
    return builder


def test_sql_renderer_requires_positive_integer_verified_ids():
    render = get_builder().render_reading_topic_sql

    for course_id, revision_id in [(0, 43), (-1, 43), ("241", 43), (True, 43)]:
        with pytest.raises(ValueError, match="positive integer"):
            render(load_batch(), course_id, revision_id)


def test_sql_is_deterministic_and_guards_topics_one_to_nine_before_topic_ten():
    batch = load_batch()
    render = get_builder().render_reading_topic_sql
    sql = render(batch, course_id=241, revision_id=43)

    assert sql == render(batch, course_id=241, revision_id=43)
    assert "-- Target course_id=241, revision_id=43" in sql
    for guard in (
        "v_source_topic_count <> 9",
        "v_revision_topic_count <> 9",
        "v_topic_match_count <> 9",
        "v_source_lesson_count <> 36",
        "v_source_question_count <> 360",
        "v_source_option_count <> 1440",
        "v_snapshot_topic_count <> 9",
        "v_snapshot_lesson_count <> 36",
        "v_snapshot_question_count <> 360",
        "v_snapshot_option_count <> 1440",
    ):
        assert guard in sql
    assert "t.order_index=10" in sql
    assert "tr.order_index=10" in sql
    assert "t.order_index>10" in sql
    assert "tr.order_index>10" in sql
    assert "VALUES(v_course_id,v_payload->>'topicName',NULL,10)" in sql
    assert sql.count("INSERT INTO topics(") == 1
    assert sql.count("INSERT INTO topic_revisions(") == 1
    assert "INSERT INTO courses(" not in sql
    assert "INSERT INTO course_revisions(" not in sql
    assert "UPDATE " not in sql
    assert "DELETE " not in sql
    for topic_name in (
        "Everyday Messages and Emails",
        "Signs and Public Notices",
        "Timetables and Schedules",
        "Invitations and Social Plans",
        "Shopping and Product Information",
        "Food, Menus, and Recipes",
        "Homes and Neighbourhoods",
        "Study and Work Texts",
        "Appointments and Health Information",
    ):
        assert topic_name in sql
    for table in (
        "lessons",
        "lesson_revisions",
        "questions",
        "question_revisions",
        "question_options",
        "question_option_revisions",
    ):
        assert f"INSERT INTO {table}(" in sql
    assert '"topicOrder":10' in sql
    assert all(lesson["title"] in sql for lesson in batch["lessons"])


def test_review_artifact_records_digests_counts_scope_audit_and_pending_approval():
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
    assert artifact["target"]["topicOrder"] == 10
    assert artifact["counts"] == {"lessonCount": 4, "questionCount": 40, "optionCount": 160}
    assert artifact["batchSha256"] == hashlib.sha256(batch_bytes).hexdigest()
    assert artifact["sqlSha256"] == hashlib.sha256(sql.encode("utf-8")).hexdigest()
    assert artifact["tests"] == {
        "command": "python -m pytest scripts -q",
        "status": "PASS",
        "result": "suite passed",
    }
    assert artifact["contentScopeAudit"]["status"] == "PASS"
    assert sum(item["evidenceExcerptCount"] for item in artifact["readingEvidence"]) == 40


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
    changed_batch["lessons"][0]["readingText"] += "\nA changed story."
    assert not is_current(approved, changed_batch, sql)
    assert not is_current(approved, batch, sql + "-- changed\n")


def test_cli_writes_review_only_files_without_connecting_to_a_database(tmp_path, capsys):
    sql_path = tmp_path / "topic-10.sql"
    review_path = tmp_path / "topic-10-review.json"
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
