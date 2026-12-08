import json
import re
import sys
from pathlib import Path

import pytest

ROOT = Path(__file__).resolve().parents[1]
BATCH = ROOT / "database" / "seed_batches" / "listening-a2-batch-10.json"
AUDIO = ROOT / "database" / "seed_batches" / "listening-a2-batch-10-audio-v2.json"
sys.path.insert(0, str(ROOT / "scripts"))
import build_listening_a2_seed as builder
import generate_listening_audio as audio_uploader


def _batch():
    return builder.load_batch(BATCH)


def _audio():
    return builder.load_audio_v2(AUDIO)


def _audio_fixture():
    batch = _batch()
    speakers = (
        ("Emma", "female", "Noah", "male", "grocery aisle"),
        ("Lily", "female", "Noah", "male", "package sizes"),
        ("Mia", "female", "Alex", "male", "grocery prices"),
        ("Sam", "male", "Rita", "female", "grocery checkout"),
    )
    voices = {"female": "en-US-AriaNeural", "male": "en-US-GuyNeural"}
    items = []
    for lesson, (first, first_gender, second, second_gender, context) in zip(
        batch["lessons"], speakers
    ):
        items.append(
            {
                "lessonId": lesson["title"],
                "fileName": lesson["audio"]["fileName"],
                "participants": [first, second],
                "intro": {
                    "voice": "en-US-GuyNeural",
                    "text": f"This conversation is about {context}. {first} asks {second} for help. {first} speaks first.",
                },
                "dialogue": [
                    {
                        "speaker": speaker,
                        "name": name,
                        "voice": voices[speaker],
                        "text": "Hello.",
                    }
                    for speaker, name in ((first_gender, first), (second_gender, second))
                ],
            }
        )
    return {"items": items}


def _uploaded_audio():
    audio = _audio()
    for index, item in enumerate(audio["items"]):
        item["audioUrl"] = f"https://cdn.example.test/listening-a2/groceries/{index}.mp3"
        item["audioPublicId"] = f"listening-a2/groceries/{index}"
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


def _render_topic_ten_sql(batch=None, audio=None):
    batch = batch or _batch()
    renderer = getattr(builder, "render_topic_ten_sql", None)
    assert callable(renderer), "Topic 10 SQL renderer must exist"
    return renderer(batch, _topic_payload(batch, audio or _uploaded_audio()))


def test_topic_ten_contains_the_four_grocery_situations():
    assert BATCH.is_file(), "Topic 10 content batch JSON must exist"
    batch = _batch()

    assert batch["topicId"] == "food-shopping-and-groceries"
    assert batch["topicName"] == "Food Shopping and Groceries"
    assert batch["orderIndex"] == 10
    assert [lesson["title"] for lesson in batch["lessons"]] == [
        "Finding a familiar item in the grocery store",
        "Choosing package sizes",
        "Comparing grocery prices",
        "Paying at the grocery checkout",
    ]

    narratives = [
        " ".join(
            [
                lesson["title"],
                lesson["objective"],
                lesson["content"],
                lesson["audio"]["script"],
                lesson["guidedPractice"],
            ]
        )
        for lesson in batch["lessons"]
    ]
    assert re.search(r"\baisle\b|\bshelf\b", narratives[0], re.IGNORECASE)
    assert re.search(r"\bpackage\b|\bpack(?:et)?\b|\bsize\b", narratives[1], re.IGNORECASE)
    assert re.search(r"\bprice\b|\bcost\b|\bbudget\b", narratives[2], re.IGNORECASE)
    assert re.search(r"\bcheckout\b|\bcashier\b", narratives[3], re.IGNORECASE)
    assert re.search(r"\breceipt\b|\bbag\b", narratives[3], re.IGNORECASE)

    out_of_scope = (
        r"\brestaurant\b",
        r"\bcaf[eé]\b",
        r"\bmenu\b",
        r"\btable booking\b",
        r"\breturn(?:ing)? (?:an? )?item\b",
        r"\bnutrition(?:al)?\b",
        r"\bmedical\b",
    )
    for narrative in narratives:
        for pattern in out_of_scope:
            assert not re.search(pattern, narrative, re.IGNORECASE)


def test_topic_ten_has_forty_questions_with_one_correct_distinct_option_each():
    assert BATCH.is_file(), "Topic 10 content batch JSON must exist"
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


def test_topic_ten_identity_is_registered_without_accepting_wrong_identity():
    assert BATCH.is_file(), "Topic 10 content batch JSON must exist"
    batch = _batch()
    assert builder.validate_batch(batch)["orderIndex"] == 10

    batch["topicName"] = "Food and Eating Out"
    with pytest.raises(ValueError, match="topic identity/order"):
        builder.validate_batch(batch)


def test_topic_ten_audio_v2_matches_lessons_with_versioned_files_and_stable_voices():
    assert AUDIO.is_file(), "Topic 10 audio-v2 manifest must exist"
    batch = _batch()
    audio = _audio()
    items = audio["items"]

    builder.validate_audio_v2(audio, batch["lessons"])
    uploader_manifest = audio_uploader.load_manifest(AUDIO, versioned=True)
    assert uploader_manifest["cloudinaryFolder"] == "learne/listening-audio/a2-groceries-v2"
    assert [item["id"] for item in uploader_manifest["items"]] == [
        lesson["title"] for lesson in batch["lessons"]
    ]
    assert [item["lessonId"] for item in items] == [
        lesson["title"] for lesson in batch["lessons"]
    ]
    assert [item["fileName"] for item in items] == [
        lesson["audio"]["fileName"] for lesson in batch["lessons"]
    ]
    file_names = [item["fileName"] for item in items]
    assert len(set(file_names)) == 4
    assert all(
        name.startswith("listen-a2-groceries-") and name.endswith("-v2.mp3")
        for name in file_names
    )
    for item, lesson in zip(items, batch["lessons"]):
        assert " ".join(turn["text"] for turn in item["dialogue"]) == lesson["audio"]["script"]

    voice_by_speaker = {}
    for item in items:
        for turn in item["dialogue"]:
            previous_voice = voice_by_speaker.setdefault(turn["speaker"], turn["voice"])
            assert turn["voice"] == previous_voice


def test_topic_ten_audio_intros_name_context_participants_and_first_speaker():
    assert AUDIO.is_file(), "Topic 10 audio-v2 manifest must exist"
    context_by_lesson = {
        "Finding a familiar item in the grocery store": r"grocery store|grocery aisle|finding (?:an? )?item",
        "Choosing package sizes": r"package sizes|package amounts|milk and cereal",
        "Comparing grocery prices": r"grocery prices|food prices|prices",
        "Paying at the grocery checkout": r"grocery checkout|paying for groceries|checkout",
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
        assert all(
            not turn["text"].startswith(f"{turn['name']}:")
            for turn in item["dialogue"]
        )


def test_topic_ten_dialogues_attribute_grocery_answers_to_the_assistant_or_cashier():
    items = _audio()["items"]

    package_dialogue = items[1]["dialogue"]
    assert package_dialogue[1]["name"] == items[1]["participants"][1]
    assert package_dialogue[1]["text"].startswith("The one-liter carton")
    package_explanations = " ".join(
        question["explanation"] for question in _batch()["lessons"][1]["questions"]
    )
    assert "Julia" not in package_explanations
    assert "Noah says" in package_explanations

    checkout_dialogue = items[3]["dialogue"]
    assert checkout_dialogue[0]["name"] == items[3]["participants"][0]
    assert checkout_dialogue[0]["text"].startswith("Hello. I have")
    assert checkout_dialogue[1]["name"] == items[3]["participants"][1]
    assert checkout_dialogue[1]["text"].startswith("That is eight dollars")


def test_topic_ten_audio_validator_rejects_intro_without_grocery_context():
    audio = _audio_fixture()
    audio["items"][0]["intro"]["text"] = (
        "Emma and Noah are speaking. Emma speaks first."
    )

    with pytest.raises(ValueError, match="topic ten intro must state its scenario context"):
        builder.validate_audio_v2(audio, _batch()["lessons"])


def test_topic_ten_sql_guards_exact_prior_topics_and_revision_snapshots():
    sql = _render_topic_ten_sql()

    assert "current_database() <> 'learne'" in sql
    assert "v_course_id BIGINT := 240" in sql
    assert "v_revision_id BIGINT := 41" in sql
    assert "tran.quoc.anh@learne.local" in sql
    assert "v_topic_order INTEGER := 10" in sql
    assert "count(*) FROM topics WHERE course_id=v_course_id) <> 9" in sql
    assert "count(*) FROM topic_revisions WHERE revision_id=v_revision_id) <> 9" in sql
    assert "count(DISTINCT t.id)" in sql
    assert "expected exactly topics one through nine before append" in sql
    for order, name in (
        (1, "Everyday Conversations"),
        (2, "Travel and Transport"),
        (3, "Shopping and Services"),
        (4, "Food and Eating Out"),
        (5, "Health and Everyday Appointments"),
        (6, "Home and Neighbourhood"),
        (7, "Weather and Weekend Plans"),
        (8, "School, Courses and Learning"),
        (9, "Work and Daily Routines"),
    ):
        assert f"order_index={order} AND name='{name}'" in sql
        assert f"tr.order_index={order} AND tr.name='{name}'" in sql
    assert "tr.description IS NOT DISTINCT FROM t.description" in sql
    assert "order_index=v_topic_order OR name='Food Shopping and Groceries'" in sql


def test_topic_ten_sql_serializes_append_and_keeps_source_revision_fields_in_sync():
    audio = _uploaded_audio()
    sql = _render_topic_ten_sql(audio=audio)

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
    assert "DELETE FROM" not in sql.upper()
    assert "UPDATE " not in sql.upper()
    assert "DROP " not in sql.upper()
    assert "TRUNCATE" not in sql.upper()


def test_topic_ten_sql_rejects_other_batches_and_mismatched_payload_identity():
    batch = _batch()
    other_batch = builder.load_batch(
        ROOT / "database" / "seed_batches" / "listening-a2-batch-9.json"
    )
    with pytest.raises(ValueError, match="Food Shopping and Groceries topic ten"):
        builder.render_topic_ten_sql(other_batch, _topic_payload(batch))

    payload = json.loads(_topic_payload(batch))
    payload["topicName"] = "Food and Eating Out"
    with pytest.raises(ValueError, match="topic ten payload identity"):
        builder.render_topic_ten_sql(batch, json.dumps(payload))


@pytest.mark.parametrize(
    ("field", "value"),
    [
        ("audioUrl", "http://cdn.example.test/insecure.mp3"),
        ("audioUrl", ""),
        ("audioPublicId", ""),
    ],
)
def test_topic_ten_sql_requires_uploaded_https_audio_and_public_ids(field, value):
    audio = _uploaded_audio()
    audio["items"][0][field] = value
    with pytest.raises(ValueError, match="topic ten lessons require uploaded HTTPS audio metadata"):
        _render_topic_ten_sql(audio=audio)


def test_topic_ten_sql_requires_unique_audio_public_ids():
    audio = _uploaded_audio()
    audio["items"][1]["audioPublicId"] = audio["items"][0]["audioPublicId"]

    with pytest.raises(ValueError, match="topic ten audio public IDs must be unique"):
        _render_topic_ten_sql(audio=audio)


def test_topic_ten_batch_renderer_routes_to_guarded_topic_ten_sql():
    sql = builder.render_batch_sql(_batch(), _uploaded_audio())

    assert "DO $listening_a2_topic_ten$" in sql
    assert "expected exactly topics one through nine before append" in sql


def test_topic_ten_review_records_local_assets_and_requires_upload_approval(tmp_path):
    batch = _batch()
    audio = _audio()
    for item in audio["items"]:
        item.pop("audioUrl", None)
        item.pop("audioPublicId", None)
        (tmp_path / item["fileName"]).write_bytes(b"mp3")

    review = builder.render_topic_ten_review(batch, audio, tmp_path)

    assert review["topicOrder"] == 10
    assert review["audioUploaded"] is False
    assert review["sqlGenerated"] is False
    assert review["sqlApplied"] is False
    assert review["approvalRequired"] is True
    assert review["status"] == "AWAITING_APPROVAL"


def test_topic_ten_cli_writes_local_review_without_upload_or_sql(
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

    monkeypatch.setattr(builder, "DEFAULT_AUDIO_V2_TEN", manifest_path)
    monkeypatch.setattr(builder, "DEFAULT_AUDIO_OUTPUT_TEN", audio_dir)
    monkeypatch.setattr(builder, "DEFAULT_SQL_TEN", sql_path)
    monkeypatch.setattr(builder, "DEFAULT_REVIEW_TEN", review_path)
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
    assert review["topicOrder"] == 10
    assert review["audioUploaded"] is False
    assert review["sqlGenerated"] is False
    assert review["sqlApplied"] is False
    assert review["approvalRequired"] is True
    assert review["status"] == "AWAITING_APPROVAL"
    assert not sql_path.exists()
    assert "upload and SQL rendering require explicit approval" in capsys.readouterr().out
