import copy
import hashlib
import json
import sys
from pathlib import Path

import pytest


SCRIPTS = Path(__file__).resolve().parent
sys.path.insert(0, str(SCRIPTS))
BATCH_PATH = SCRIPTS.parent / "database" / "reading_batches" / "a2-reading-topic-6.json"

try:
    import build_a2_reading_topic_6 as builder
except ModuleNotFoundError:
    builder = None


def load_batch():
    return json.loads(BATCH_PATH.read_text(encoding="utf-8"))


def get_builder():
    assert builder is not None, "topic-6 reading builder has not been implemented"
    return builder


def test_validator_accepts_the_topic_six_batch():
    batch = load_batch()

    assert get_builder().validate_reading_batch(batch) == batch


@pytest.mark.parametrize(
    ("change", "message"),
    [
        (lambda data: data["course"].update({"teacherEmail": "other@learne.local"}), "course identity"),
        (lambda data: data.update({"topicOrder": 5}), "topic identity/order"),
        (lambda data: data.update({"futureTopics": []}), "unexpected batch fields"),
        (
            lambda data: data["lessons"][0]["questions"][0].update(
                {"evidenceExcerpt": "not on the menu"}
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


def test_sql_renderer_requires_positive_integer_verified_ids():
    render = get_builder().render_reading_topic_sql

    for course_id, revision_id in [(0, 900002), (-1, 900002), ("900001", 900002), (True, 900002)]:
        with pytest.raises(ValueError, match="positive integer"):
            render(load_batch(), course_id, revision_id)


def test_sql_is_deterministic_and_appends_only_topic_six_after_topics_one_to_five():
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
    for topic_name in (
        "Everyday Messages and Emails",
        "Signs and Public Notices",
        "Timetables and Schedules",
        "Invitations and Social Plans",
        "Shopping and Product Information",
    ):
        assert topic_name in sql
    assert "v_source_topic_count <> 5" in sql
    assert "v_revision_topic_count <> 5" in sql
    assert "topic six must be absent" in sql.casefold()
    assert "order_index BETWEEN 7 AND 10" in sql
    assert "VALUES(v_course_id,v_payload->>'topicName',NULL,6)" in sql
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
    assert '"topicOrder":6' in sql
    assert all(lesson["title"] in sql for lesson in batch["lessons"])
    assert "Food, Menus, and Recipes topic 6" in sql
    assert "topic 7" not in sql.casefold()


def test_renderer_rejects_a_batch_with_a_different_teacher_or_topic():
    render = get_builder().render_reading_topic_sql
    batch = copy.deepcopy(load_batch())
    batch["course"]["teacherEmail"] = "other@learne.local"

    with pytest.raises(ValueError, match="course identity"):
        render(batch, course_id=900001, revision_id=900002)

    batch = copy.deepcopy(load_batch())
    batch["topicOrder"] = 5
    with pytest.raises(ValueError, match="topic identity/order"):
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
    assert artifact["target"]["topicOrder"] == 6
    assert artifact["counts"] == {"lessonCount": 4, "questionCount": 40, "optionCount": 160}
    assert artifact["batchSha256"] == hashlib.sha256(batch_bytes).hexdigest()
    assert artifact["sqlSha256"] == hashlib.sha256(sql.encode("utf-8")).hexdigest()
    assert artifact["tests"]["status"] == "PENDING"
    assert sum(item["evidenceExcerptCount"] for item in artifact["readingEvidence"]) == 40
    assert all(item["evidence"][0]["excerpt"] for item in artifact["readingEvidence"])


def test_review_artifact_rejects_sql_rendered_from_a_different_batch():
    batch = load_batch()
    changed_batch = copy.deepcopy(batch)
    changed_batch["lessons"][0]["questions"][0]["options"][1]["text"] = "A different item"
    sql = get_builder().render_reading_topic_sql(changed_batch, course_id=900001, revision_id=900002)

    with pytest.raises(ValueError, match="SQL does not match the supplied batch and target IDs"):
        get_builder().build_review_artifact(batch, sql)


def test_changed_batch_or_sql_digest_invalidates_prior_approval():
    batch = load_batch()
    sql = get_builder().render_reading_topic_sql(batch, course_id=900001, revision_id=900002)
    batch_bytes = BATCH_PATH.read_bytes()
    approved = get_builder().build_review_artifact(batch, sql, batch_bytes=batch_bytes)
    approved["approvalStatus"] = "APPROVED"
    is_current = get_builder().approval_is_current

    assert is_current(approved, batch, sql, batch_bytes=batch_bytes)

    changed_batch = copy.deepcopy(batch)
    changed_batch["lessons"][0]["readingText"] += "\nA new menu note."
    assert not is_current(approved, changed_batch, sql)
    assert not is_current(approved, batch, sql + "-- changed\n")


def test_cli_writes_review_only_files_and_does_not_connect_to_a_database(tmp_path, capsys):
    sql_path = tmp_path / "topic-6.sql"
    review_path = tmp_path / "topic-6-review.json"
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


def test_food_fair_correction_updates_only_the_guarded_source_and_revision_question():
    batch = load_batch()
    render = get_builder().render_food_fair_question_correction_sql
    target_ids = {
        "course_id": 241,
        "revision_id": 43,
        "topic_id": 1654,
        "topic_revision_id": 289,
        "lesson_id": 5061,
        "lesson_revision_id": 888,
        "question_id": 57236,
        "question_revision_id": 8885,
    }
    sql = render(batch, **target_ids)

    assert sql == render(batch, **target_ids)
    assert "Which stall is open from 12:00?" in sql
    assert "Which stall opens at 12:00?" in sql
    assert "q.question_text=v_old_question_text" in sql
    assert "qr.question_text=v_old_question_text" in sql
    assert sql.count("UPDATE questions") == 1
    assert sql.count("UPDATE question_revisions") == 1
    assert "UPDATE lessons" not in sql
    assert "UPDATE lesson_revisions" not in sql
    assert "INSERT INTO " not in sql
    assert "DELETE FROM " not in sql
    assert all(str(value) in sql for value in target_ids.values())


def test_food_fair_correction_review_binds_corrected_batch_and_exact_sql():
    batch = load_batch()
    batch_bytes = BATCH_PATH.read_bytes()
    target_ids = {
        "course_id": 241,
        "revision_id": 43,
        "topic_id": 1654,
        "topic_revision_id": 289,
        "lesson_id": 5061,
        "lesson_revision_id": 888,
        "question_id": 57236,
        "question_revision_id": 8885,
    }
    sql = get_builder().render_food_fair_question_correction_sql(batch, **target_ids)
    review = get_builder().build_food_fair_question_correction_review_artifact(
        batch,
        sql,
        batch_bytes=batch_bytes,
        previous_batch_sha256="2429b654a76058c82c98abc3921123c8fe6f3c267d975a0902f20c2d57667919",
        previous_sql_sha256="32456ea99f284677e5853edec3bb7d7f48883af1c57392a46c584f3bb29101d3",
        **target_ids,
    )

    assert review["approvalStatus"] == "PENDING"
    assert review["approvalRequired"] is True
    assert review["previousApplication"]["status"] == "APPLIED"
    assert review["previousApplication"]["batchSha256"] == (
        "2429b654a76058c82c98abc3921123c8fe6f3c267d975a0902f20c2d57667919"
    )
    assert review["change"]["beforeQuestionText"] == "Which stall is open from 12:00?"
    assert review["change"]["afterQuestionText"] == "Which stall opens at 12:00?"
    assert review["batchSha256"] == hashlib.sha256(batch_bytes).hexdigest()
    assert review["sqlSha256"] == hashlib.sha256(sql.encode("utf-8")).hexdigest()
