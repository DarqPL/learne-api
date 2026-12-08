import copy
import json
import re
import sys
from pathlib import Path

import pytest

ROOT = Path(__file__).resolve().parents[1]
BATCH = ROOT / "database" / "seed_batches" / "listening-a2-batch-6.json"
AUDIO = ROOT / "database" / "seed_batches" / "listening-a2-batch-6-audio-v2.json"
GENERATED = ROOT / "database" / "realistic-content" / "generated-audio" / "listening-a2-home-neighbourhood-v2"
sys.path.insert(0, str(ROOT / "scripts"))
import build_listening_a2_seed as builder


def _batch():
    return builder.load_batch(BATCH)


def test_topic_six_contains_the_four_home_and_neighbourhood_situations():
    batch = _batch()

    assert batch["topicId"] == "home-and-neighbourhood"
    assert batch["topicName"] == "Home and Neighbourhood"
    assert batch["orderIndex"] == 6
    assert [lesson["title"] for lesson in batch["lessons"]] == [
        "Describing rooms at home",
        "Finding a familiar place nearby",
        "Giving walking directions to the park",
        "Talking about local facilities and neighbours",
    ]


def test_topic_six_has_forty_questions_with_one_correct_distinct_option_each():
    batch = _batch()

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


def test_topic_six_focuses_on_home_and_neighbourhood_not_earlier_topics():
    batch = _batch()
    text = json.dumps(batch, ensure_ascii=False).lower()

    assert re.search(r"\bbedroom\b|\bliving room\b", text)
    assert re.search(r"\bwhere\b", text)
    assert re.search(r"\bturn\b|\bwalk\b", text)
    assert re.search(r"\bneighbou?r", text)
    for off_topic in (
        r"\bairport\b",
        r"\bbus\b",
        r"\btrain\b",
        r"\brestaurant\b",
        r"\bappointment\b",
        r"\bdoctor\b",
        r"\bshopping\b",
    ):
        assert not re.search(off_topic, text)


def test_topic_six_audio_intros_name_context_participants_and_first_speaker():
    batch = _batch()
    audio = json.loads(AUDIO.read_text(encoding="utf-8"))
    items = builder.validate_audio_v2(audio, batch["lessons"])["items"]
    context_terms = {
        "Describing rooms at home": "home",
        "Finding a familiar place nearby": "library",
        "Giving walking directions to the park": "park",
        "Talking about local facilities and neighbours": "neighbour",
    }

    for item in items:
        intro = item["intro"]["text"]
        assert context_terms[item["lessonId"]] in intro.lower()
        assert all(name in intro for name in item["participants"])
        assert re.search(
            rf"{re.escape(item['dialogue'][0]['name'])} speaks first",
            intro,
            re.IGNORECASE,
        )


def test_topic_six_audio_uses_stable_voices_and_unique_versioned_files():
    batch = _batch()
    items = builder.validate_audio_v2(
        json.loads(AUDIO.read_text(encoding="utf-8")), batch["lessons"]
    )["items"]
    voice_by_speaker = {}

    for item in items:
        for turn in item["dialogue"]:
            previous_voice = voice_by_speaker.setdefault(turn["speaker"], turn["voice"])
            assert turn["voice"] == previous_voice

    file_names = [item["fileName"] for item in items]
    assert len(set(file_names)) == 4
    assert all(
        name.startswith("listen-a2-home-neighbourhood-") and name.endswith("-v2.mp3")
        for name in file_names
    )


def test_topic_six_audio_validation_rejects_an_intro_without_its_scenario():
    batch = _batch()
    audio = json.loads(AUDIO.read_text(encoding="utf-8"))
    audio["items"][0]["intro"]["text"] = "Maya and Leo are speaking. Maya speaks first."

    with pytest.raises(ValueError, match="scenario context"):
        builder.validate_audio_v2(audio, batch["lessons"])


def _uploaded_audio():
    audio = copy.deepcopy(json.loads(AUDIO.read_text(encoding="utf-8")))
    for item in audio["items"]:
        item["audioUrl"] = f"https://cdn.example.test/{item['fileName']}"
        item["audioPublicId"] = f"home-neighbourhood/{Path(item['fileName']).stem}"
    return audio


def test_topic_six_renderer_guards_target_and_exact_prior_topics_and_snapshots():
    sql = builder.render_batch_sql(_batch(), _uploaded_audio())
    prior_topics = (
        "Everyday Conversations",
        "Travel and Transport",
        "Shopping and Services",
        "Food and Eating Out",
        "Health and Everyday Appointments",
    )

    assert "current_database() <> 'learne'" in sql
    assert "v_course_id BIGINT := 240" in sql
    assert "v_revision_id BIGINT := 41" in sql
    assert "v_topic_order INTEGER := 6" in sql
    assert "expected exactly topics one through five before append" in sql
    assert "prior topic revision snapshots mismatch" in sql
    for order, name in enumerate(prior_topics, start=1):
        assert f"order_index={order} AND name='{name}'" in sql
        assert f"tr.order_index={order} AND tr.name='{name}'" in sql
    assert sql.count("INSERT INTO topics(") == 1
    assert sql.count("INSERT INTO topic_revisions(") == 1
    assert sql.count("audio_url") == 2
    assert sql.count("audio_public_id") == 2
    assert "DELETE FROM" not in sql.upper()
    assert "UPDATE " not in sql.upper()
    assert "DROP " not in sql.upper()
    assert "TRUNCATE" not in sql.upper()


def test_topic_six_renderer_rejects_extra_revision_snapshots():
    sql = builder.render_batch_sql(_batch(), _uploaded_audio())

    assert "(SELECT count(*) FROM topic_revisions WHERE revision_id=v_revision_id) <> 5 OR" in sql


def test_topic_six_renderer_rejects_an_existing_order_or_topic_name():
    sql = builder.render_batch_sql(_batch(), _uploaded_audio())

    assert "order_index=v_topic_order OR name='Home and Neighbourhood'" in sql
    assert "topic six already exists" in sql


def test_topic_six_review_artifact_keeps_local_audio_pending_approval():
    audio = copy.deepcopy(json.loads(AUDIO.read_text(encoding="utf-8")))
    for item in audio["items"]:
        item.pop("audioUrl", None)
        item.pop("audioPublicId", None)
    review = builder.render_topic_six_review(_batch(), audio, GENERATED, None)

    assert review["topicOrder"] == 6
    assert review["lessonCount"] == 4
    assert review["questionCount"] == 40
    assert review["audioUploaded"] is False
    assert review["sqlApplied"] is False
    assert review["sqlGenerated"] is False
    assert review["status"] == "AWAITING_APPROVAL"
    assert len(review["audioFiles"]) == 4
    assert all(item["bytes"] > 0 for item in review["audioFiles"])


def test_topic_six_review_artifact_marks_secure_uploaded_audio_without_applying_sql():
    review = builder.render_topic_six_review(_batch(), _uploaded_audio(), GENERATED, "BEGIN; COMMIT;")

    assert review["audioUploaded"] is True
    assert review["approvalRequired"] is False
    assert review["sqlApplied"] is False
    assert review["sqlGenerated"] is True
    assert review["status"] == "REVIEW_ONLY"


@pytest.mark.parametrize(
    ("audio_url", "public_id"),
    [
        ("http://cdn.example.test/audio.mp3", "home-neighbourhood/audio"),
        ("https://", "home-neighbourhood/audio"),
        ("https://cdn.example.test/audio.mp3", ""),
    ],
)
def test_topic_six_renderer_requires_valid_https_audio_and_public_ids(audio_url, public_id):
    audio = _uploaded_audio()
    audio["items"][0]["audioUrl"] = audio_url
    audio["items"][0]["audioPublicId"] = public_id

    with pytest.raises(ValueError, match="uploaded HTTPS audio metadata"):
        builder.render_batch_sql(_batch(), audio)
