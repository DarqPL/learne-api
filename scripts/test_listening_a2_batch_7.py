import json
import re
import sys
from pathlib import Path

import pytest

ROOT = Path(__file__).resolve().parents[1]
BATCH = ROOT / "database" / "seed_batches" / "listening-a2-batch-7.json"
AUDIO = ROOT / "database" / "seed_batches" / "listening-a2-batch-7-audio-v2.json"
sys.path.insert(0, str(ROOT / "scripts"))
import build_listening_a2_seed as builder


def _batch():
    return builder.load_batch(BATCH)


def _audio():
    return builder.load_audio_v2(AUDIO)


def _topic_payload(batch=None, audio=None):
    batch = batch or _batch()
    audio = audio or _audio()
    lessons = []
    for lesson, item in zip(batch["lessons"], audio["items"]):
        prepared = json.loads(json.dumps(lesson))
        prepared["audio"]["audioUrl"] = item.get("audioUrl")
        prepared["audio"]["audioPublicId"] = item.get("audioPublicId")
        lessons.append(prepared)
    return json.dumps(
        {
            "topicId": batch["topicId"],
            "topicName": batch["topicName"],
            "topicDescription": batch["topicDescription"],
            "orderIndex": batch["orderIndex"],
            "lessons": lessons,
        },
        ensure_ascii=False,
    )


def _uploaded_audio():
    audio = _audio()
    for index, item in enumerate(audio["items"]):
        item["audioUrl"] = f"https://cdn.example.test/listening-a2/{index}.mp3"
        item["audioPublicId"] = f"listening-a2/weather-weekend/{index}"
    return audio


def test_topic_seven_contains_the_four_weather_and_weekend_situations():
    batch = _batch()

    assert batch["topicId"] == "weather-and-weekend-plans"
    assert batch["topicName"] == "Weather and Weekend Plans"
    assert batch["orderIndex"] == 7
    assert [lesson["title"] for lesson in batch["lessons"]] == [
        "Understanding a simple weather forecast",
        "Arranging a weekend meet-up",
        "Changing an outdoor plan because of rain",
        "Talking about a recent weekend activity",
    ]


def test_topic_seven_has_forty_questions_with_one_correct_distinct_option_each():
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


def test_topic_seven_stays_within_weather_and_recreational_weekend_plans():
    text = json.dumps(_batch(), ensure_ascii=False).lower()

    assert re.search(r"\bforecast\b|\bweather\b", text)
    assert re.search(r"\bclothes\b|\bjacket\b", text)
    assert re.search(r"\bweekend\b|\bsaturday\b|\bsunday\b", text)
    assert re.search(r"\brain\b", text)
    assert re.search(r"\bindoor\b|\binside\b", text)
    assert re.search(r"\blast weekend\b|\byesterday\b", text)
    for off_topic in (
        r"\bairport\b",
        r"\bbus\b",
        r"\btrain\b",
        r"\bticket\b",
        r"\brestaurant\b",
        r"\bshopping\b",
        r"\bdoctor\b",
        r"\bappointment\b",
        r"\bturn left\b",
    ):
        assert not re.search(off_topic, text)


def test_topic_seven_audio_v2_matches_lessons_and_uses_stable_versioned_voices():
    batch = _batch()
    audio = _audio()
    items = audio["items"]

    assert [item["lessonId"] for item in items] == [
        lesson["title"] for lesson in batch["lessons"]
    ]
    builder.validate_audio_v2(audio, batch["lessons"])
    assert [item["fileName"] for item in items] == [
        lesson["audio"]["fileName"] for lesson in batch["lessons"]
    ]
    file_names = [item["fileName"] for item in items]
    assert len(set(file_names)) == 4
    assert all(
        name.startswith("listen-a2-weather-weekend-") and name.endswith("-v2.mp3")
        for name in file_names
    )

    voice_by_speaker = {}
    for item in items:
        assert {turn["speaker"] for turn in item["dialogue"]} == {"male", "female"}
        for turn in item["dialogue"]:
            previous_voice = voice_by_speaker.setdefault(turn["speaker"], turn["voice"])
            assert turn["voice"] == previous_voice


def test_topic_seven_audio_intros_cover_context_participants_and_first_speaker():
    batch = _batch()
    items = _audio()["items"]
    context_by_lesson = {
        "Understanding a simple weather forecast": r"forecast|weather",
        "Arranging a weekend meet-up": r"weekend|meet",
        "Changing an outdoor plan because of rain": r"rain|indoor",
        "Talking about a recent weekend activity": r"last weekend|pottery",
    }

    for item in items:
        intro = item["intro"]["text"]
        assert re.search(context_by_lesson[item["lessonId"]], intro, re.IGNORECASE)
        assert all(name in intro for name in item["participants"])
        assert re.search(
            rf"{re.escape(item['dialogue'][0]['name'])} speaks first",
            intro,
            re.IGNORECASE,
        )


def test_topic_seven_audio_validator_rejects_unversioned_filenames():
    batch = _batch()
    audio = _audio()
    audio["items"][0]["fileName"] = "weather-weekend-01.mp3"

    with pytest.raises(ValueError, match="topic seven audio filenames"):
        builder.validate_audio_v2(audio, batch["lessons"])


def test_topic_seven_audio_validator_requires_each_scenario_in_its_intro():
    batch = _batch()
    audio = _audio()
    item = audio["items"][2]
    item["intro"]["text"] = (
        f"{item['participants'][0]} and {item['participants'][1]} are speaking. "
        f"{item['dialogue'][0]['name']} speaks first."
    )

    with pytest.raises(ValueError, match="topic seven intro must state its scenario"):
        builder.validate_audio_v2(audio, batch["lessons"])


def test_topic_seven_sql_guards_exact_six_topics_and_revision_snapshots():
    batch = _batch()
    sql = builder.render_topic_seven_sql(batch, _topic_payload(batch, _uploaded_audio()))

    assert "current_database() <> 'learne'" in sql
    assert "v_course_id BIGINT := 240" in sql
    assert "v_revision_id BIGINT := 41" in sql
    assert "tran.quoc.anh@learne.local" in sql
    assert "v_topic_order INTEGER := 7" in sql
    assert "count(*) FROM topics WHERE course_id=v_course_id) <> 6" in sql
    assert "count(*) FROM topic_revisions WHERE revision_id=v_revision_id) <> 6" in sql
    for order, name in enumerate(
        (
            "Everyday Conversations",
            "Travel and Transport",
            "Shopping and Services",
            "Food and Eating Out",
            "Health and Everyday Appointments",
            "Home and Neighbourhood",
        ),
        start=1,
    ):
        assert f"order_index={order} AND name='{name}'" in sql
        assert f"tr.order_index={order} AND tr.name='{name}'" in sql
    assert "order_index=v_topic_order OR name='Weather and Weekend Plans'" in sql
    assert "INSERT INTO topics" in sql
    assert "INSERT INTO topic_revisions" in sql
    assert sql.count("v_lesson->'audio'->>'audioUrl'") == 2
    assert sql.count("v_lesson->'audio'->>'audioPublicId'") == 2
    assert sql.count("v_question->>'questionText'") == 2
    assert sql.count("v_option->>'text'") == 2
    assert "DELETE FROM" not in sql.upper()
    assert "UPDATE " not in sql.upper()
    assert "DROP " not in sql.upper()
    assert "TRUNCATE" not in sql.upper()


def test_topic_seven_batch_renderer_includes_transcripts_and_uploaded_audio():
    batch = _batch()
    audio = _uploaded_audio()

    sql = builder.render_batch_sql(batch, audio)

    assert "DO $listening_a2_topic_seven$" in sql
    for item in audio["items"]:
        assert item["audioUrl"] in sql
        assert item["audioPublicId"] in sql
    first_turn = audio["items"][0]["dialogue"][0]["text"]
    assert first_turn in sql


def test_topic_seven_option_snapshots_reference_the_inserted_source_option():
    sql = builder.render_batch_sql(_batch(), _uploaded_audio())

    assert "VALUES(v_question_revision_id,v_option_id,v_option->>'text'" in sql


def test_topic_seven_option_snapshot_order_matches_source_option_order():
    sql = builder.render_batch_sql(_batch(), _uploaded_audio())

    assert "(SELECT count(*) FROM question_option_revisions WHERE question_revision_id=v_question_revision_id)" in sql
    assert "(SELECT count(*)-1 FROM question_option_revisions WHERE question_revision_id=v_question_revision_id)" not in sql


@pytest.mark.parametrize(
    ("field", "value"),
    [
        ("orderIndex", 6),
        ("topicId", "home-and-neighbourhood"),
        ("course", {"name": "wrong"}),
    ],
)
def test_topic_seven_sql_rejects_non_target_batch_identity(field, value):
    batch = _batch()
    batch[field] = value

    with pytest.raises(ValueError):
        builder.render_topic_seven_sql(batch, _topic_payload(_batch(), _uploaded_audio()))


@pytest.mark.parametrize(
    ("field", "value"),
    [
        ("topicId", "home-and-neighbourhood"),
        ("topicName", "Home and Neighbourhood"),
        ("orderIndex", 6),
    ],
)
def test_topic_seven_sql_rejects_mismatched_payload_identity(field, value):
    batch = _batch()
    payload = json.loads(_topic_payload(batch, _uploaded_audio()))
    payload[field] = value

    with pytest.raises(ValueError, match="topic seven payload identity"):
        builder.render_topic_seven_sql(batch, json.dumps(payload))


def test_topic_seven_sql_rejects_questions_that_differ_from_the_approved_batch():
    batch = _batch()
    payload = json.loads(_topic_payload(batch, _uploaded_audio()))
    payload["lessons"][0]["questions"][0]["options"][0]["text"] = "Changed option"

    with pytest.raises(ValueError, match="approved batch lessons"):
        builder.render_topic_seven_sql(batch, json.dumps(payload))


def test_topic_seven_sql_requires_unique_uploaded_https_audio_metadata():
    batch = _batch()
    audio = _uploaded_audio()
    audio["items"][0]["audioUrl"] = "http://cdn.example.test/unsafe.mp3"
    with pytest.raises(ValueError, match="uploaded HTTPS audio metadata"):
        builder.render_topic_seven_sql(batch, _topic_payload(batch, audio))

    audio = _uploaded_audio()
    audio["items"][1]["audioPublicId"] = audio["items"][0]["audioPublicId"]
    with pytest.raises(ValueError, match="public IDs must be unique"):
        builder.render_topic_seven_sql(batch, _topic_payload(batch, audio))


def test_topic_seven_cli_uses_its_manifest_for_validate_only(monkeypatch, capsys):
    monkeypatch.setattr(
        sys,
        "argv",
        [
            "build_listening_a2_seed.py",
            "--input",
            str(BATCH),
            "--validate-only",
        ],
    )

    builder.main()

    assert "Validated 4 lessons and 40 questions" in capsys.readouterr().out


def test_topic_seven_review_reports_local_audio_upload_and_sql_state(tmp_path):
    batch = _batch()
    audio = _uploaded_audio()
    for item in audio["items"]:
        (tmp_path / item["fileName"]).write_bytes(b"test audio")

    artifact = builder.render_topic_seven_review(
        batch,
        audio,
        tmp_path,
        "BEGIN;\nCOMMIT;\n",
    )

    assert artifact["topicOrder"] == 7
    assert artifact["lessonCount"] == 4
    assert artifact["questionCount"] == 40
    assert artifact["audioUploaded"] is True
    assert artifact["sqlGenerated"] is True
    assert artifact["sqlApplied"] is False
    assert artifact["status"] == "REVIEW_ONLY"
    assert len(artifact["audioFiles"]) == 4
