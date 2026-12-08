import json
import re
import sys
from pathlib import Path

import pytest

ROOT = Path(__file__).resolve().parents[1]
BATCH = ROOT / "database" / "seed_batches" / "listening-a2-batch-9.json"
AUDIO = ROOT / "database" / "seed_batches" / "listening-a2-batch-9-audio-v2.json"
sys.path.insert(0, str(ROOT / "scripts"))
import build_listening_a2_seed as builder
import generate_listening_audio as audio_uploader


def _batch():
    return builder.load_batch(BATCH)


def _audio():
    return builder.load_audio_v2(AUDIO)


def _uploaded_audio():
    audio = _audio()
    for index, item in enumerate(audio["items"]):
        item["audioUrl"] = f"https://cdn.example.test/listening-a2/work-routines/{index}.mp3"
        item["audioPublicId"] = f"listening-a2/work-routines/{index}"
    return audio


def _topic_payload(batch=None, audio=None):
    batch = batch or _batch()
    audio = audio or _uploaded_audio()
    lessons = []
    for source_lesson, item in zip(batch["lessons"], audio["items"]):
        lesson = json.loads(json.dumps(source_lesson))
        lesson["audio"]["audioUrl"] = item.get("audioUrl")
        lesson["audio"]["audioPublicId"] = item.get("audioPublicId")
        lessons.append(lesson)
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


def _render_topic_nine_sql(batch=None, audio=None):
    batch = batch or _batch()
    renderer = getattr(builder, "render_topic_nine_sql", None)
    assert callable(renderer), "Topic 9 SQL renderer must exist"
    return renderer(batch, _topic_payload(batch, audio or _uploaded_audio()))


def _audio_fixture():
    batch = _batch()
    speakers = (
        ("Maria", "female", "Ben", "male", "usual workday"),
        ("Tom", "male", "Ana", "female", "routine task"),
        ("Nina", "female", "Sam", "male", "work shift"),
        ("Jay", "male", "Maya", "female", "printer paper"),
    )
    items = []
    for lesson, (first, first_gender, second, second_gender, context) in zip(batch["lessons"], speakers):
        voices = {"female": "en-US-AriaNeural", "male": "en-US-GuyNeural"}
        items.append(
            {
                "lessonId": lesson["title"],
                "fileName": lesson["audio"]["fileName"],
                "participants": [first, second],
                "intro": {
                    "voice": "en-US-GuyNeural",
                    "text": f"This conversation is about a {context}. {first} asks {second} for help. {first} speaks first.",
                },
                "dialogue": [
                    {"speaker": speaker, "name": name, "voice": voices[speaker], "text": "Hello."}
                    for speaker, name in ((first_gender, first), (second_gender, second))
                ],
            }
        )
    return {"items": items}


def test_topic_nine_contains_the_four_workplace_situations():
    assert BATCH.is_file(), "Topic 9 content batch JSON must exist"
    batch = _batch()

    assert batch["topicId"] == "work-and-daily-routines"
    assert batch["topicName"] == "Work and Daily Routines"
    assert batch["orderIndex"] == 9
    assert [lesson["title"] for lesson in batch["lessons"]] == [
        "Talking about a usual workday",
        "Asking for help with a routine task",
        "Changing a work shift",
        "Getting help with a small work problem",
    ]


def test_topic_nine_has_forty_questions_with_one_correct_distinct_option_each():
    assert BATCH.is_file(), "Topic 9 content batch JSON must exist"
    batch = _batch()

    assert len(batch["lessons"]) == 4
    assert sum(len(lesson["questions"]) for lesson in batch["lessons"]) == 40
    question_texts = []
    for lesson in batch["lessons"]:
        assert len(lesson["questions"]) == 10
        question_texts.extend(question["questionText"] for question in lesson["questions"])
        for question in lesson["questions"]:
            options = question["options"]
            assert len(options) == 4
            assert len({option["text"] for option in options}) == 4
            correct = [option["text"] for option in options if option["isCorrect"]]
            assert correct == [question["correctAnswer"]]
    assert len(set(question_texts)) == 40


def test_topic_nine_keeps_workplace_content_general_and_non_specialist():
    assert BATCH.is_file(), "Topic 9 content batch JSON must exist"
    batch = _batch()
    text = json.dumps(batch, ensure_ascii=False).lower()

    for lesson in batch["lessons"]:
        assert re.search(r"\bwork(?:day|place)?\b|\bcolleague\b|\bshift\b|\btask\b", lesson["content"], re.IGNORECASE)
    for out_of_scope in (
        r"\bemergency\b",
        r"\bfire\b",
        r"\belectric(?:al)?\b",
        r"\bhazard(?:ous)?\b",
        r"\bsafety procedure\b",
        r"\blegal advice\b",
        r"\bcontract dispute\b",
        r"\bharassment\b",
        r"\btechnical jargon\b",
        r"\bdoctor\b",
        r"\bhomework\b",
        r"\bclassroom\b",
    ):
        assert not re.search(out_of_scope, text)


def test_topic_nine_audio_v2_matches_lessons_and_uses_stable_versioned_voices():
    assert AUDIO.is_file(), "Topic 9 audio-v2 manifest must exist"
    batch = _batch()
    audio = _audio()
    items = audio["items"]

    builder.validate_audio_v2(audio, batch["lessons"])
    assert [item["lessonId"] for item in items] == [
        lesson["title"] for lesson in batch["lessons"]
    ]
    assert [item["fileName"] for item in items] == [
        lesson["audio"]["fileName"] for lesson in batch["lessons"]
    ]
    file_names = [item["fileName"] for item in items]
    assert len(set(file_names)) == 4
    assert all(
        name.startswith("listen-a2-work-routines-") and name.endswith("-v2.mp3")
        for name in file_names
    )

    voice_by_speaker = {}
    for item in items:
        for turn in item["dialogue"]:
            previous_voice = voice_by_speaker.setdefault(turn["speaker"], turn["voice"])
            assert turn["voice"] == previous_voice


def test_topic_nine_audio_manifest_meets_versioned_uploader_contract():
    manifest = audio_uploader.load_manifest(AUDIO, versioned=True)

    assert manifest["cloudinaryFolder"] == "learne/listening-audio/a2-work-routines-v2"
    assert [item["id"] for item in manifest["items"]] == [
        lesson["title"] for lesson in _batch()["lessons"]
    ]


def test_topic_nine_audio_intros_cover_context_participants_and_first_speaker():
    assert AUDIO.is_file(), "Topic 9 audio-v2 manifest must exist"
    context_by_lesson = {
        "Talking about a usual workday": r"usual workday|workday",
        "Asking for help with a routine task": r"routine task|morning list",
        "Changing a work shift": r"shift",
        "Getting help with a small work problem": r"printer paper|work problem",
    }

    for item in _audio()["items"]:
        intro = item["intro"]["text"]
        assert re.search(context_by_lesson[item["lessonId"]], intro, re.IGNORECASE)
        assert all(name in intro for name in item["participants"])
        assert re.search(
            rf"{re.escape(item['dialogue'][0]['name'])} speaks first",
            intro,
            re.IGNORECASE,
        )


def test_topic_nine_audio_validator_rejects_intro_without_scenario_context():
    audio = _audio_fixture()
    audio["items"][0]["intro"]["text"] = "Maria and Ben are speaking. Maria speaks first."

    with pytest.raises(ValueError, match="topic nine intro must state its scenario context"):
        builder.validate_audio_v2(audio, _batch()["lessons"])


def test_topic_nine_sql_guards_exact_prior_topics_and_revision_snapshots():
    batch = _batch()
    audio = _uploaded_audio()
    sql = _render_topic_nine_sql(batch, audio)

    assert "current_database() <> 'learne'" in sql
    assert "v_course_id BIGINT := 240" in sql
    assert "v_revision_id BIGINT := 41" in sql
    assert "tran.quoc.anh@learne.local" in sql
    assert "v_topic_order INTEGER := 9" in sql
    assert "count(*) FROM topics WHERE course_id=v_course_id) <> 8" in sql
    assert "count(*) FROM topic_revisions WHERE revision_id=v_revision_id) <> 8" in sql
    expected_topics = (
        (1, "Everyday Conversations", "Understand familiar conversations, make plans, ask for clarification, and handle simple everyday problems."),
        (2, "Travel and Transport", "Understand everyday public transport information, tickets, timetable changes, and simple travel delays."),
        (3, "Shopping and Services", "Understand simple shopping conversations and ask for information about local services."),
        (4, "Food and Eating Out", "Understand simple conversations about ordering food, restaurant bookings, menu choices, and meals."),
        (5, "Health and Everyday Appointments", "Understand simple conversations about appointments, common symptoms, pharmacy questions, and opening hours."),
        (6, "Home and Neighbourhood", "Understand simple conversations about rooms at home, familiar nearby places, walking directions, and local facilities."),
        (7, "Weather and Weekend Plans", "Understand simple weather forecasts, clothing choices, weekend arrangements, weather-related changes, and recent activities."),
        (8, "School, Courses and Learning", "Understand simple class times and rooms, materials to bring, classroom instructions, homework, and the next lesson."),
    )
    for order, name, description in expected_topics:
        assert f"order_index={order} AND name='{name}' AND description='{description}'" in sql
        assert f"tr.order_index={order} AND tr.name='{name}'" in sql
    assert "tr.description IS NOT DISTINCT FROM t.description" in sql
    assert "count(DISTINCT t.id)" in sql
    assert "expected exactly topics one through eight before append" in sql
    assert "order_index=v_topic_order OR name='Work and Daily Routines'" in sql


def test_topic_nine_sql_serializes_appends_and_preserves_uploaded_lesson_data():
    audio = _uploaded_audio()
    sql = _render_topic_nine_sql(audio=audio)

    lock_statement = "PERFORM 1 FROM courses WHERE id=v_course_id FOR UPDATE;"
    assert lock_statement in sql
    assert sql.index(lock_statement) < sql.index("IF EXISTS (SELECT 1 FROM topics")
    assert "INSERT INTO topics" in sql
    assert "INSERT INTO topic_revisions" in sql
    assert "INSERT INTO lesson_revisions" in sql
    assert "INSERT INTO question_revisions" in sql
    assert "INSERT INTO question_option_revisions" in sql
    assert sql.count("v_lesson->'audio'->>'audioUrl'") == 2
    assert sql.count("v_lesson->'audio'->>'audioPublicId'") == 2
    assert "VALUES(v_question_revision_id,v_option_id,v_option->>'text'" in sql
    for item in audio["items"]:
        assert item["audioUrl"] in sql
        assert item["audioPublicId"] in sql
    assert audio["items"][0]["dialogue"][0]["text"] in sql
    assert "DELETE FROM" not in sql.upper()
    assert "UPDATE " not in sql.upper()
    assert "DROP " not in sql.upper()
    assert "TRUNCATE" not in sql.upper()


def test_topic_nine_sql_rejects_wrong_batch_and_payload_identity():
    batch = _batch()
    other_batch = builder.load_batch(
        ROOT / "database" / "seed_batches" / "listening-a2-batch-8.json"
    )
    with pytest.raises(ValueError, match="Work and Daily Routines topic nine"):
        builder.render_topic_nine_sql(other_batch, _topic_payload(batch))

    changed_payload = json.loads(_topic_payload(batch))
    changed_payload["topicName"] = "Another Topic"
    with pytest.raises(ValueError, match="topic nine payload identity"):
        builder.render_topic_nine_sql(batch, json.dumps(changed_payload))


@pytest.mark.parametrize(
    ("field", "value", "message"),
    [
        ("audioUrl", "http://cdn.example.test/unsafe.mp3", "uploaded HTTPS audio metadata"),
        ("audioUrl", "", "uploaded HTTPS audio metadata"),
        ("audioPublicId", "", "uploaded HTTPS audio metadata"),
    ],
)
def test_topic_nine_sql_requires_uploaded_https_audio_and_public_ids(field, value, message):
    audio = _uploaded_audio()
    audio["items"][0][field] = value
    with pytest.raises(ValueError, match=message):
        _render_topic_nine_sql(audio=audio)


def test_topic_nine_sql_requires_unique_audio_public_ids():
    audio = _uploaded_audio()
    audio["items"][1]["audioPublicId"] = audio["items"][0]["audioPublicId"]

    with pytest.raises(ValueError, match="public IDs must be unique"):
        _render_topic_nine_sql(audio=audio)


def test_topic_nine_batch_renderer_uses_the_guarded_topic_nine_sql():
    batch = _batch()
    audio = _uploaded_audio()
    sql = builder.render_batch_sql(batch, audio)

    assert "DO $listening_a2_topic_nine$" in sql
    assert "expected exactly topics one through eight before append" in sql
    for item in audio["items"]:
        assert item["audioUrl"] in sql
        assert item["audioPublicId"] in sql


def test_topic_nine_cli_keeps_sql_unrendered_without_uploaded_audio(
    monkeypatch, tmp_path, capsys
):
    audio = _audio()
    for item in audio["items"]:
        item.pop("audioUrl", None)
        item.pop("audioPublicId", None)
    manifest_path = tmp_path / "audio-v2.json"
    manifest_path.write_text(json.dumps(audio), encoding="utf-8")
    audio_dir = tmp_path / "audio"
    audio_dir.mkdir()
    for item in audio["items"]:
        (audio_dir / item["fileName"]).write_bytes(b"mp3")
    sql_path = tmp_path / "append.sql"
    review_path = tmp_path / "review.json"

    monkeypatch.setattr(builder, "DEFAULT_AUDIO_V2_NINE", manifest_path, raising=False)
    monkeypatch.setattr(builder, "DEFAULT_AUDIO_OUTPUT_NINE", audio_dir, raising=False)
    monkeypatch.setattr(builder, "DEFAULT_SQL_NINE", sql_path, raising=False)
    monkeypatch.setattr(builder, "DEFAULT_REVIEW_NINE", review_path, raising=False)
    monkeypatch.setattr(builder, "DEFAULT_SQL", sql_path)
    monkeypatch.setattr(
        sys,
        "argv",
        [
            "build_listening_a2_seed.py",
            "--input",
            str(BATCH),
            "--audio-v2-manifest",
            str(manifest_path),
        ],
    )

    builder.main()

    review = json.loads(review_path.read_text(encoding="utf-8"))
    assert review["topicOrder"] == 9
    assert review["audioUploaded"] is False
    assert review["sqlGenerated"] is False
    assert review["sqlApplied"] is False
    assert review["approvalRequired"] is True
    assert not sql_path.exists()
    assert "upload and SQL rendering require explicit approval" in capsys.readouterr().out


