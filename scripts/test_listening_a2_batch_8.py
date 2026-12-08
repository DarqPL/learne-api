import json
import re
import sys
from pathlib import Path

import pytest

ROOT = Path(__file__).resolve().parents[1]
BATCH = ROOT / "database" / "seed_batches" / "listening-a2-batch-8.json"
AUDIO = ROOT / "database" / "seed_batches" / "listening-a2-batch-8-audio-v2.json"
sys.path.insert(0, str(ROOT / "scripts"))
import build_listening_a2_seed as builder


def _batch():
    return builder.load_batch(BATCH)


def _audio():
    return builder.load_audio_v2(AUDIO)


def _uploaded_audio():
    audio = _audio()
    for index, item in enumerate(audio["items"]):
        item["audioUrl"] = f"https://cdn.example.test/listening-a2/school-learning/{index}.mp3"
        item["audioPublicId"] = f"listening-a2/school-learning/{index}"
    return audio


def _unuploaded_audio():
    audio = _audio()
    for item in audio["items"]:
        item.pop("audioUrl", None)
        item.pop("audioPublicId", None)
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


def _audio_fixture():
    batch = _batch()
    speakers = (
        ("Nora", "Leo"),
        ("David", "Emma"),
        ("Ms Patel", "Alex"),
        ("Mateo", "Linh"),
    )
    items = []
    for lesson, (first, second) in zip(batch["lessons"], speakers):
        items.append(
            {
                "lessonId": lesson["title"],
                "fileName": lesson["audio"]["fileName"],
                "participants": [first, second],
                "intro": {
                    "voice": "en-US-GuyNeural",
                    "text": f"{first} and {second} are speaking. {first} speaks first.",
                },
                "dialogue": [
                    {"speaker": "female", "name": first, "voice": "en-US-AriaNeural", "text": "Hello."},
                    {"speaker": "male", "name": second, "voice": "en-US-GuyNeural", "text": "Hello."},
                ],
            }
        )
    return {"items": items}


def test_topic_eight_contains_the_four_classroom_situations():
    assert BATCH.is_file(), "Topic 8 content batch JSON must exist"
    batch = _batch()

    assert batch["topicId"] == "school-courses-and-learning"
    assert batch["topicName"] == "School, Courses and Learning"
    assert batch["orderIndex"] == 8
    assert [lesson["title"] for lesson in batch["lessons"]] == [
        "Asking about the class day, time, and room",
        "Finding out what materials to bring",
        "Asking for repetition or a simple explanation",
        "Talking about homework and the next class",
    ]


def test_topic_eight_has_forty_questions_with_one_correct_distinct_option_each():
    assert BATCH.is_file(), "Topic 8 content batch JSON must exist"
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


def test_topic_eight_uses_adult_inclusive_common_classroom_context():
    assert BATCH.is_file(), "Topic 8 content batch JSON must exist"
    batch = _batch()
    text = json.dumps(batch, ensure_ascii=False).lower()

    assert all(
        any(word in lesson["content"].lower() for word in ("class", "course", "teacher"))
        for lesson in batch["lessons"]
    )
    for assumption in (
        r"\bprimary school\b",
        r"\bhigh school\b",
        r"\bgrade [1-9]\b",
        r"\bhomeroom\b",
        r"\bschool bus\b",
        r"\btablet\b",
        r"\bgrading scale\b",
        r"\bchildren only\b",
        r"\bteenager\b",
    ):
        assert not re.search(assumption, text)


def test_topic_eight_stays_distinct_from_work_travel_and_service_situations():
    assert BATCH.is_file(), "Topic 8 content batch JSON must exist"
    text = json.dumps(_batch(), ensure_ascii=False).lower()

    for classroom_context in (r"\bclass\b", r"\broom\b", r"\bbook\b", r"\brepeat\b|\bexplain\b", r"\bhomework\b"):
        assert re.search(classroom_context, text)
    for off_topic in (
        r"\bwork shift\b",
        r"\bairport\b",
        r"\btrain\b",
        r"\bticket\b",
        r"\brestaurant\b",
        r"\bdoctor\b",
        r"\bweather forecast\b",
        r"\bweekend meet-up\b",
    ):
        assert not re.search(off_topic, text)


def test_topic_eight_audio_v2_matches_lessons_and_uses_stable_versioned_voices():
    assert AUDIO.is_file(), "Topic 8 audio-v2 manifest must exist"
    batch = _batch()
    items = _audio()["items"]

    assert [item["lessonId"] for item in items] == [
        lesson["title"] for lesson in batch["lessons"]
    ]
    builder.validate_audio_v2(_audio(), batch["lessons"])
    assert [item["fileName"] for item in items] == [
        lesson["audio"]["fileName"] for lesson in batch["lessons"]
    ]
    file_names = [item["fileName"] for item in items]
    assert len(set(file_names)) == 4
    assert all(
        name.startswith("listen-a2-school-learning-") and name.endswith("-v2.mp3")
        for name in file_names
    )

    voice_by_speaker = {}
    for item in items:
        for turn in item["dialogue"]:
            previous_voice = voice_by_speaker.setdefault(turn["speaker"], turn["voice"])
            assert turn["voice"] == previous_voice


def test_topic_eight_audio_intros_cover_context_participants_and_first_speaker():
    assert AUDIO.is_file(), "Topic 8 audio-v2 manifest must exist"
    context_by_lesson = {
        "Asking about the class day, time, and room": r"class|room",
        "Finding out what materials to bring": r"materials|bring",
        "Asking for repetition or a simple explanation": r"instruction|repeat|explain",
        "Talking about homework and the next class": r"homework|next class",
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


def test_topic_eight_audio_validator_rejects_intro_without_scenario_context():
    batch = _batch()
    audio = _audio_fixture()
    audio["items"][0]["intro"]["text"] = "Nora and Leo are speaking. Nora speaks first."

    with pytest.raises(ValueError, match="topic eight intro must state its scenario context"):
        builder.validate_audio_v2(audio, batch["lessons"])


def test_topic_eight_cli_selects_its_manifest_for_validate_only(monkeypatch, capsys):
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

    try:
        builder.main()
    except (FileNotFoundError, ValueError) as error:
        validation_error = error
    else:
        validation_error = None

    assert validation_error is None, f"Topic 8 CLI validation failed: {validation_error}"
    assert "Validated 4 lessons and 40 questions" in capsys.readouterr().out


def test_topic_eight_cli_sql_bytes_match_review_metadata(monkeypatch, tmp_path, capsys):
    audio_dir = tmp_path / "audio"
    audio_dir.mkdir()
    for item in _audio()["items"]:
        (audio_dir / item["fileName"]).write_bytes(b"mp3")
    sql_path = tmp_path / "append.sql"
    review_path = tmp_path / "review.json"
    monkeypatch.setattr(builder, "DEFAULT_AUDIO_OUTPUT_EIGHT", audio_dir)
    monkeypatch.setattr(builder, "DEFAULT_SQL_EIGHT", sql_path)
    monkeypatch.setattr(builder, "DEFAULT_REVIEW_EIGHT", review_path)
    monkeypatch.setattr(
        sys,
        "argv",
        [
            "build_listening_a2_seed.py",
            "--input",
            str(BATCH),
            "--audio-v2-manifest",
            str(AUDIO),
        ],
    )

    builder.main()

    review = json.loads(review_path.read_text(encoding="utf-8"))
    assert review["sqlBytes"] == sql_path.stat().st_size
    capsys.readouterr()


def _render_topic_eight_sql(batch=None, audio=None):
    batch = batch or _batch()
    renderer = getattr(builder, "render_topic_eight_sql", None)
    assert callable(renderer), "Topic 8 SQL renderer must exist"
    return renderer(batch, _topic_payload(batch, audio or _uploaded_audio()))


def test_topic_eight_sql_guards_exact_seven_topics_and_revision_snapshots():
    sql = _render_topic_eight_sql()

    assert "current_database() <> 'learne'" in sql
    assert "v_course_id BIGINT := 240" in sql
    assert "v_revision_id BIGINT := 41" in sql
    assert "tran.quoc.anh@learne.local" in sql
    assert "v_topic_order INTEGER := 8" in sql
    assert "count(*) FROM topics WHERE course_id=v_course_id) <> 7" in sql
    assert "count(*) FROM topic_revisions WHERE revision_id=v_revision_id) <> 7" in sql
    for order, name in enumerate(
        (
            "Everyday Conversations",
            "Travel and Transport",
            "Shopping and Services",
            "Food and Eating Out",
            "Health and Everyday Appointments",
            "Home and Neighbourhood",
            "Weather and Weekend Plans",
        ),
        start=1,
    ):
        assert f"order_index={order} AND name='{name}'" in sql
        assert f"tr.order_index={order} AND tr.name='{name}'" in sql
    assert "order_index=v_topic_order OR name='School, Courses and Learning'" in sql
    assert "INSERT INTO topics" in sql
    assert "INSERT INTO topic_revisions" in sql
    assert "VALUES(v_question_revision_id,v_option_id,v_option->>'text'" in sql
    assert "(SELECT count(*) FROM question_option_revisions WHERE question_revision_id=v_question_revision_id)" in sql
    assert "(SELECT count(*)-1 FROM question_option_revisions WHERE question_revision_id=v_question_revision_id)" not in sql
    assert "DELETE FROM" not in sql.upper()
    assert "UPDATE " not in sql.upper()
    assert "DROP " not in sql.upper()
    assert "TRUNCATE" not in sql.upper()


def test_topic_eight_sql_guards_prior_topic_descriptions_and_snapshot_consistency():
    sql = _render_topic_eight_sql()
    expected_topics = (
        (1, "Everyday Conversations", "Understand familiar conversations, make plans, ask for clarification, and handle simple everyday problems."),
        (2, "Travel and Transport", "Understand everyday public transport information, tickets, timetable changes, and simple travel delays."),
        (3, "Shopping and Services", "Understand simple shopping conversations and ask for information about local services."),
        (4, "Food and Eating Out", "Understand simple conversations about ordering food, restaurant bookings, menu choices, and meals."),
        (5, "Health and Everyday Appointments", "Understand simple conversations about appointments, common symptoms, pharmacy questions, and opening hours."),
        (6, "Home and Neighbourhood", "Understand simple conversations about rooms at home, familiar nearby places, walking directions, and local facilities."),
        (7, "Weather and Weekend Plans", "Understand simple weather forecasts, clothing choices, weekend arrangements, weather-related changes, and recent activities."),
    )

    for order, name, description in expected_topics:
        assert f"order_index={order} AND name='{name}' AND description='{description}'" in sql
    assert "tr.description IS NOT DISTINCT FROM t.description" in sql


def test_topic_eight_sql_serializes_concurrent_appends_for_the_course():
    sql = _render_topic_eight_sql()

    lock_statement = "PERFORM 1 FROM courses WHERE id=v_course_id FOR UPDATE;"
    assert lock_statement in sql
    assert sql.index(lock_statement) < sql.index("IF EXISTS (SELECT 1 FROM topics")


def test_topic_eight_batch_renderer_includes_dialogue_and_uploaded_audio():
    batch = _batch()
    audio = _uploaded_audio()
    sql = builder.render_batch_sql(batch, audio)

    assert "DO $listening_a2_topic_eight$" in sql
    for item in audio["items"]:
        assert item["audioUrl"] in sql
        assert item["audioPublicId"] in sql
    assert audio["items"][0]["dialogue"][0]["text"] in sql


def test_topic_eight_sql_rejects_non_target_batch_and_payload_identity():
    batch = _batch()
    payload = _topic_payload(batch, _uploaded_audio())
    batch["orderIndex"] = 7
    with pytest.raises(ValueError):
        _render_topic_eight_sql(batch, _uploaded_audio())

    batch = _batch()
    changed = json.loads(payload)
    changed["topicName"] = "Home and Neighbourhood"
    renderer = getattr(builder, "render_topic_eight_sql", None)
    assert callable(renderer), "Topic 8 SQL renderer must exist"
    with pytest.raises(ValueError, match="topic eight payload identity"):
        renderer(batch, json.dumps(changed))


def test_topic_eight_sql_requires_unique_uploaded_https_audio_metadata():
    batch = _batch()
    audio = _uploaded_audio()
    audio["items"][0]["audioUrl"] = "http://cdn.example.test/unsafe.mp3"
    with pytest.raises(ValueError, match="uploaded HTTPS audio metadata"):
        _render_topic_eight_sql(batch, audio)

    audio = _uploaded_audio()
    audio["items"][1]["audioPublicId"] = audio["items"][0]["audioPublicId"]
    with pytest.raises(ValueError, match="public IDs must be unique"):
        _render_topic_eight_sql(batch, audio)


def test_topic_eight_cli_keeps_sql_unrendered_without_uploaded_audio(
    monkeypatch, tmp_path, capsys
):
    batch = _batch()
    audio = _unuploaded_audio()
    manifest_path = tmp_path / "audio-v2.json"
    manifest_path.write_text(json.dumps(audio), encoding="utf-8")
    audio_dir = tmp_path / "audio"
    audio_dir.mkdir()
    for item in audio["items"]:
        (audio_dir / item["fileName"]).write_bytes(b"mp3")
    sql_path = tmp_path / "append.sql"
    review_path = tmp_path / "review.json"

    monkeypatch.setattr(builder, "DEFAULT_AUDIO_V2_EIGHT", manifest_path)
    monkeypatch.setattr(builder, "DEFAULT_AUDIO_OUTPUT_EIGHT", audio_dir)
    monkeypatch.setattr(builder, "DEFAULT_SQL_EIGHT", sql_path, raising=False)
    monkeypatch.setattr(builder, "DEFAULT_REVIEW_EIGHT", review_path, raising=False)
    monkeypatch.setattr(
        sys,
        "argv",
        ["build_listening_a2_seed.py", "--input", str(BATCH)],
    )

    builder.main()

    assert review_path.is_file(), "Topic 8 CLI review artifact must exist"
    review = json.loads(review_path.read_text(encoding="utf-8"))
    assert not sql_path.exists()
    assert review["approvalRequired"] is True
    assert review["audioUploaded"] is False
    assert review["sqlGenerated"] is False
    assert "explicit approval" in capsys.readouterr().out


def test_topic_eight_cli_writes_review_sql_after_uploaded_manifest(
    monkeypatch, tmp_path
):
    audio = _uploaded_audio()
    manifest_path = tmp_path / "audio-v2.json"
    manifest_path.write_text(json.dumps(audio), encoding="utf-8")
    audio_dir = tmp_path / "audio"
    audio_dir.mkdir()
    for item in audio["items"]:
        (audio_dir / item["fileName"]).write_bytes(b"mp3")
    sql_path = tmp_path / "append.sql"
    review_path = tmp_path / "review.json"

    monkeypatch.setattr(builder, "DEFAULT_AUDIO_V2_EIGHT", manifest_path)
    monkeypatch.setattr(builder, "DEFAULT_AUDIO_OUTPUT_EIGHT", audio_dir)
    monkeypatch.setattr(builder, "DEFAULT_SQL_EIGHT", sql_path, raising=False)
    monkeypatch.setattr(builder, "DEFAULT_REVIEW_EIGHT", review_path, raising=False)
    monkeypatch.setattr(
        sys,
        "argv",
        ["build_listening_a2_seed.py", "--input", str(BATCH)],
    )

    builder.main()

    assert review_path.is_file(), "Topic 8 CLI review artifact must exist"
    assert sql_path.is_file(), "Topic 8 CLI SQL artifact must exist for uploaded audio"
    sql = sql_path.read_text(encoding="utf-8")
    review = json.loads(review_path.read_text(encoding="utf-8"))
    assert "DO $listening_a2_topic_eight$" in sql
    assert review["audioUploaded"] is True
    assert review["sqlGenerated"] is True
    assert review["sqlApplied"] is False
