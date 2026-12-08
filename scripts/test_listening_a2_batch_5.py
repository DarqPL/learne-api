import json
from pathlib import Path

import pytest

ROOT = Path(__file__).resolve().parents[1]
BATCH = ROOT / "database" / "seed_batches" / "listening-a2-batch-5.json"
AUDIO = ROOT / "database" / "seed_batches" / "listening-a2-batch-5-audio-v2.json"
GENERATED = ROOT / "database" / "realistic-content" / "generated-audio" / "listening-a2-health-appointments-v2"


def test_topic_five_content_has_a2_everyday_health_scope_and_question_shape():
    batch = json.loads(BATCH.read_text(encoding="utf-8"))
    assert batch["topicId"] == "health-and-everyday-appointments"
    assert batch["topicName"] == "Health and Everyday Appointments"
    assert batch["orderIndex"] == 5
    assert len(batch["lessons"]) == 4
    assert sum(len(lesson["questions"]) for lesson in batch["lessons"]) == 40
    for lesson in batch["lessons"]:
        assert len(lesson["questions"]) == 10
        for question in lesson["questions"]:
            options = question["options"]
            assert len(options) == 4
            assert len({option["text"] for option in options}) == 4
            correct = [option["text"] for option in options if option["isCorrect"]]
            assert correct == [question["correctAnswer"]]


def test_topic_five_avoids_diagnosis_dosage_and_emergency_claims():
    batch = json.loads(BATCH.read_text(encoding="utf-8"))
    all_text = json.dumps(batch, ensure_ascii=False).lower()
    for prohibited in ("diagnose", "dosage", "take two", "emergency", "ambulance", "prescription dose"):
        assert prohibited not in all_text


def test_topic_five_audio_manifest_matches_batch_and_has_uploaded_assets():
    batch = json.loads(BATCH.read_text(encoding="utf-8"))
    manifest = json.loads(AUDIO.read_text(encoding="utf-8"))
    assert len(manifest["items"]) == 4
    assert [item["lessonId"] for item in manifest["items"]] == [lesson["title"] for lesson in batch["lessons"]]
    assert all(item["id"] == item["lessonId"] for item in manifest["items"])
    assert len({item["fileName"] for item in manifest["items"]}) == 4
    assert all(item["fileName"].startswith("listen-a2-health-appointments-") and item["fileName"].endswith("-v2.mp3") for item in manifest["items"])
    assert all("dialogue" in item and len(item["dialogue"]) >= 2 for item in manifest["items"])
    assert all((GENERATED / item["fileName"]).is_file() and (GENERATED / item["fileName"]).stat().st_size > 0 for item in manifest["items"])


def test_topic_five_renderer_has_independent_guarded_append_path():
    import sys
    sys.path.insert(0, str(ROOT / "scripts"))
    import build_listening_a2_seed as builder

    batch = builder.load_batch(BATCH)
    audio = builder.load_audio_v2(AUDIO)
    for item in audio["items"]:
        item["audioUrl"] = f"https://cdn.example.test/{item['fileName']}"
        item["audioPublicId"] = f"health-test/{item['fileName']}"
    sql = builder.render_batch_sql(batch, audio)
    assert "v_course_id BIGINT := 240" in sql
    assert "v_revision_id BIGINT := 41" in sql
    assert "v_topic_order INTEGER := 5" in sql
    assert "exactly topics one through four before append" in sql
    assert "Health and Everyday Appointments" in sql
    assert "topic five already exists" in sql


def test_topic_five_validate_only_allows_unuploaded_manifest():
    import sys
    sys.path.insert(0, str(ROOT / "scripts"))
    import build_listening_a2_seed as builder

    batch = builder.load_batch(BATCH)
    manifest = json.loads(AUDIO.read_text(encoding="utf-8"))
    assert len(builder.validate_audio_v2(manifest, batch["lessons"])["items"]) == 4


def test_topic_five_cli_can_synthesize_before_upload_and_sql_render():
    import sys
    sys.path.insert(0, str(ROOT / "scripts"))
    import build_listening_a2_seed as builder

    source = (ROOT / "scripts" / "build_listening_a2_seed.py").read_text(encoding="utf-8")
    cli = source[source.index("def main():"):]
    topic_five = cli.split('if batch.get("orderIndex") == 5:', 1)[1].split('if batch.get("orderIndex") == 4:', 1)[0]
    assert topic_five.index("synthesize_audio_v2_item") < topic_five.index("render_batch_sql(batch, audio)")
