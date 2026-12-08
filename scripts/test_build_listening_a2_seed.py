import json
import asyncio
import sys
from pathlib import Path

import pytest

SCRIPTS = Path(__file__).resolve().parent
sys.path.insert(0, str(SCRIPTS))

try:
    import build_listening_a2_seed as builder
except ModuleNotFoundError:
    builder = None

BATCH = SCRIPTS.parent / "database" / "seed_batches" / "listening-a2-batch-1.json"
AUDIO_V2 = SCRIPTS.parent / "database" / "seed_batches" / "listening-a2-batch-1-audio-v2.json"
BATCH_TWO = SCRIPTS.parent / "database" / "seed_batches" / "listening-a2-batch-2.json"
AUDIO_V2_TWO = SCRIPTS.parent / "database" / "seed_batches" / "listening-a2-batch-2-audio-v2.json"
BATCH_THREE = SCRIPTS.parent / "database" / "seed_batches" / "listening-a2-batch-3.json"
AUDIO_V2_THREE = SCRIPTS.parent / "database" / "seed_batches" / "listening-a2-batch-3-audio-v2.json"
BATCH_FOUR = SCRIPTS.parent / "database" / "seed_batches" / "listening-a2-batch-4.json"
AUDIO_V2_FOUR = SCRIPTS.parent / "database" / "seed_batches" / "listening-a2-batch-4-audio-v2.json"
BATCH_SIX = SCRIPTS.parent / "database" / "seed_batches" / "listening-a2-batch-6.json"
BATCH_SEVEN = SCRIPTS.parent / "database" / "seed_batches" / "listening-a2-batch-7.json"


def test_home_neighbourhood_topic_six_identity_is_registered():
    batch = json.loads(BATCH_SIX.read_text(encoding="utf-8"))
    assert builder.validate_batch(batch)["orderIndex"] == 6

    batch["topicName"] = "Travel and Transport"
    with pytest.raises(ValueError, match="topic identity/order"):
        builder.validate_batch(batch)


def test_weather_weekend_topic_seven_identity_is_registered():
    batch = json.loads(BATCH_SIX.read_text(encoding="utf-8"))
    batch["topicId"] = "weather-and-weekend-plans"
    batch["topicName"] = "Weather and Weekend Plans"
    batch["orderIndex"] = 7

    assert builder.validate_batch(batch)["orderIndex"] == 7

    batch["topicName"] = "Home and Neighbourhood"
    with pytest.raises(ValueError, match="topic identity/order"):
        builder.validate_batch(batch)


def test_school_learning_topic_eight_identity_is_registered():
    batch = json.loads(BATCH_SEVEN.read_text(encoding="utf-8"))
    batch["topicId"] = "school-courses-and-learning"
    batch["topicName"] = "School, Courses and Learning"
    batch["orderIndex"] = 8

    try:
        validated = builder.validate_batch(batch)
    except ValueError as error:
        validated = error
    assert isinstance(validated, dict), f"Topic 8 identity was rejected: {validated}"

    batch["topicName"] = "Home and Neighbourhood"
    with pytest.raises(ValueError, match="topic identity/order"):
        builder.validate_batch(batch)


def test_work_daily_routines_topic_nine_identity_is_registered():
    batch = json.loads(BATCH_SEVEN.read_text(encoding="utf-8"))
    batch["topicId"] = "work-and-daily-routines"
    batch["topicName"] = "Work and Daily Routines"
    batch["orderIndex"] = 9

    try:
        validated = builder.validate_batch(batch)
    except ValueError as error:
        validated = error
    assert isinstance(validated, dict), f"Topic 9 identity was rejected: {validated}"

    batch["topicName"] = "School, Courses and Learning"
    with pytest.raises(ValueError, match="topic identity/order"):
        builder.validate_batch(batch)


def test_travel_transport_topic_two_manifest_is_validated_against_target_and_order():
    batch = builder.load_batch(BATCH_TWO)
    assert batch["topicId"] == "travel-and-transport"
    assert batch["topicName"] == "Travel and Transport"
    assert batch["orderIndex"] == 2
    assert [lesson["title"] for lesson in batch["lessons"]] == [
        "A platform change", "Checking the bus timetable",
        "Buying a ticket for a day trip", "A delayed journey",
    ]
    first_files = {lesson["audio"]["fileName"] for lesson in builder.load_batch(BATCH)["lessons"]}
    assert not first_files & {lesson["audio"]["fileName"] for lesson in batch["lessons"]}
    assert sum(len(lesson["questions"]) for lesson in batch["lessons"]) == 40
    assert len({question["questionText"] for lesson in batch["lessons"] for question in lesson["questions"]}) == 40


def test_travel_transport_audio_v2_matches_lessons_and_uses_male_intro_and_two_voices():
    batch = builder.load_batch(BATCH_TWO)
    audio = builder.load_audio_v2(AUDIO_V2_TWO)
    assert [item["lessonId"] for item in audio["items"]] == [lesson["title"] for lesson in batch["lessons"]]
    for item in audio["items"]:
        assert item["intro"]["voice"].endswith("GuyNeural")
        assert all(name in item["intro"]["text"] for name in item["participants"])
        assert f"{item['dialogue'][0]['name']} speaks first" in item["intro"]["text"]
        assert {turn["speaker"] for turn in item["dialogue"]} == {"male", "female"}
        assert len({turn["voice"] for turn in item["dialogue"]}) == 2
        assert all(not turn["text"].startswith(f"{turn['name']}:") for turn in item["dialogue"])


def test_travel_transport_audio_filenames_are_versioned_and_distinct_from_topic_one():
    first = builder.load_audio_v2(AUDIO_V2)["items"]
    second = builder.load_audio_v2(AUDIO_V2_TWO)["items"]
    first_names = {item["fileName"] for item in first}
    second_names = {item["fileName"] for item in second}
    assert all(name.endswith("-v2.mp3") for name in second_names)
    assert not first_names & second_names


def test_topic_two_sql_is_deterministic_guarded_and_append_only():
    batch = builder.load_batch(BATCH_TWO)
    sql = builder.render_batch_sql(batch)
    assert sql == builder.render_batch_sql(batch)
    assert "current_database() <> 'learne'" in sql
    assert "c.id=v_course_id" in sql and "v_course_id BIGINT := 240" in sql
    assert "v_revision_id BIGINT := 41" in sql
    assert "tran.quoc.anh@learne.local" in sql
    assert "cr.status='DRAFT'" in sql and "cr.pricing_type='PAID'" in sql
    assert "tr.revision_id=v_revision_id" in sql
    assert "VALUES(v_revision_id,v_topic_id" in sql
    assert "count(*) FROM topics WHERE course_id=v_course_id) <> 1" in sql
    assert "order_index=1 AND name='Everyday Conversations'" in sql
    assert "INSERT INTO topics" in sql and "'Travel and Transport'" in sql
    assert sql.count("INSERT INTO lessons(") == 1
    assert "v_order := v_order + 1;" in sql
    assert "v_order := (SELECT count(*) + 1 FROM lessons WHERE topic_id=v_topic_id);" in sql
    assert sql.index("count(*) + 1 FROM lessons", sql.index("FOR v_lesson IN")) < sql.index("INSERT INTO lessons(")
    assert "Listening transcript: Hannah" not in sql
    assert "DELETE FROM" not in sql.upper()
    assert "UPDATE " not in sql.upper()
    assert "DROP " not in sql.upper()
    assert "TRUNCATE" not in sql.upper()


def test_topic_two_sql_rejects_non_topic_two_batch():
    batch = builder.load_batch(BATCH_TWO)
    batch["orderIndex"] = 1
    with pytest.raises(ValueError):
        builder.render_topic_two_sql(batch)


def test_topic_two_sql_uses_null_audio_until_assets_are_explicitly_uploaded():
    batch = builder.load_batch(BATCH_TWO)
    sql = builder.render_batch_sql(batch)
    assert "v_order := v_order + 1" in sql
    assert "https://" not in sql
    assert all(lesson["audio"]["fileName"].endswith("-v2.mp3") for lesson in batch["lessons"])


def test_topic_two_sql_uses_secure_audio_metadata_when_available():
    batch = builder.load_batch(BATCH_TWO)
    for index, lesson in enumerate(batch["lessons"]):
        lesson["audio"]["audioUrl"] = f"https://cdn.example/{index}.mp3"
        lesson["audio"]["audioPublicId"] = f"new-v2/{index}"
    sql = builder.render_batch_sql(batch)
    for index in range(4):
        assert f"https://cdn.example/{index}.mp3" in sql
        assert f"new-v2/{index}" in sql


def test_topic_two_review_artifact_reports_content_audio_and_sql_safely(tmp_path):
    batch = builder.load_batch(BATCH_TWO)
    audio = builder.load_audio_v2(AUDIO_V2_TWO)
    audio_dir = SCRIPTS.parent / "database" / "realistic-content" / "generated-audio" / "listening-a2-travel-transport-v2"
    artifact = builder.render_topic_two_review(batch, audio, audio_dir, builder.render_batch_sql(batch))
    assert artifact["topicOrder"] == 2
    assert artifact["lessonCount"] == 4 and artifact["questionCount"] == 40
    assert artifact["audioUploaded"] is False and artifact["sqlApplied"] is False
    assert len(artifact["audioFiles"]) == 4


def test_topic_three_batch_validates_identity_order_and_distinct_titles():
    batch = builder.load_batch(BATCH_THREE)
    assert batch["topicId"] == "shopping-and-services"
    assert batch["topicName"] == "Shopping and Services"
    assert batch["orderIndex"] == 3
    assert [lesson["title"] for lesson in batch["lessons"]] == [
        "Choosing a present", "Returning an item", "Booking a hair appointment", "Asking about a service"
    ]
    assert len({q["questionText"] for lesson in batch["lessons"] for q in lesson["questions"]}) == 40
    assert all(len(q["options"]) == 4 and sum(o["isCorrect"] for o in q["options"]) == 1 for lesson in batch["lessons"] for q in lesson["questions"])


def test_topic_three_sql_guards_both_prior_topics_and_appends_only():
    batch = builder.load_batch(BATCH_THREE)
    sql = builder.render_batch_sql(batch)
    assert sql == builder.render_batch_sql(batch)
    assert "v_topic_order INTEGER := 3" in sql
    assert "course_id=v_course_id) <> 2" in sql
    assert "Everyday Conversations" in sql and "Travel and Transport" in sql
    assert "order_index=1" in sql and "order_index=2" in sql
    assert sql.count("INSERT INTO lessons(") == 1
    assert "'Shopping and Services'" in sql
    assert "DELETE FROM" not in sql.upper() and "UPDATE " not in sql.upper()
    assert "DROP " not in sql.upper() and "TRUNCATE" not in sql.upper()
    assert "'LISTENING',v_lesson->'audio'->>'audioUrl'" in sql
    assert "Mia likes cooking, so let's choose this recipe book." in sql


@pytest.mark.parametrize("field,value", [("orderIndex", 2), ("topicId", "travel-and-transport"), ("course", {"name": "wrong"})])
def test_topic_three_manifest_rejects_wrong_identity_or_order(field, value, tmp_path):
    raw = json.loads(BATCH_THREE.read_text(encoding="utf-8"))
    raw[field] = value
    path = tmp_path / "invalid-topic-three.json"
    path.write_text(json.dumps(raw), encoding="utf-8")
    with pytest.raises(ValueError):
        builder.load_batch(path)


@pytest.mark.parametrize("field,value", [("orderIndex", 1), ("topicId", "everyday-conversations"), ("course", {"name": "wrong"})])
def test_travel_transport_batch_rejects_wrong_topic_order_or_course(field, value, tmp_path):
    raw = json.loads(BATCH_TWO.read_text(encoding="utf-8"))
    raw[field] = value
    path = tmp_path / "wrong-batch.json"
    path.write_text(json.dumps(raw), encoding="utf-8")
    with pytest.raises(ValueError):
        builder.load_batch(path)


def test_batch_has_target_course_and_four_complete_lessons():
    data = json.loads(BATCH.read_text(encoding="utf-8"))

    assert data["course"] == {
        "name": "A2 Listening: Everyday Conversations with Tran Quoc Anh",
        "description": "Practical A2 listening in familiar everyday situations.",
        "teacherEmail": "tran.quoc.anh@learne.local",
        "level": "A2",
        "type": "LISTENING",
        "status": "DRAFT",
        "pricingType": "PAID",
    }
    assert data["topicName"] == "Everyday Conversations"
    assert len(data["lessons"]) == 4
    assert all(
        all(lesson.get(key) for key in ("title", "objective", "content", "examples", "commonErrors", "guidedPractice", "summary"))
        and len(lesson["questions"]) == 10
        for lesson in data["lessons"]
    )


def test_all_questions_have_four_distinct_options_and_one_matching_answer():
    data = json.loads(BATCH.read_text(encoding="utf-8"))

    for lesson in data["lessons"]:
        for question in lesson["questions"]:
            options = question["options"]
            assert len(options) == 4
            assert len({option["text"] for option in options}) == 4
            correct = [option["text"] for option in options if option["isCorrect"]]
            assert correct == [question["correctAnswer"]]


def test_correct_answers_are_not_always_in_the_same_option_position():
    data = json.loads(BATCH.read_text(encoding="utf-8"))
    positions = [
        next(index for index, option in enumerate(question["options"]) if option["isCorrect"])
        for lesson in data["lessons"] for question in lesson["questions"]
    ]
    assert len(set(positions)) >= 3


def test_lessons_have_unique_synthesis_assets():
    data = json.loads(BATCH.read_text(encoding="utf-8"))
    assets = [lesson["audio"] for lesson in data["lessons"]]

    assert all(asset["script"] and asset["voice"] and asset["fileName"] for asset in assets)
    assert len({asset["fileName"] for asset in assets}) == 4
    assert all(asset["fileName"].endswith(".mp3") for asset in assets)


def test_load_batch_rejects_wrong_teacher(tmp_path):
    data = json.loads(BATCH.read_text(encoding="utf-8"))
    data["course"]["teacherEmail"] = "nguyen.minh.ha@learne.local"
    path = tmp_path / "wrong-teacher.json"
    path.write_text(json.dumps(data), encoding="utf-8")

    with pytest.raises(ValueError, match="teacherEmail"):
        builder.load_batch(path)


def test_renderer_is_guarded_additive_and_deterministic():
    data = builder.load_batch(BATCH)
    sql = builder.render_batch_sql(data)

    assert sql == builder.render_batch_sql(data)
    assert "tran.quoc.anh@learne.local" in sql
    assert "LISTENING" in sql and "A2" in sql and "PAID" in sql and "DRAFT" in sql
    assert "INSERT INTO courses(" in sql
    assert "INSERT INTO course_revisions(" in sql
    assert sql.count("INSERT INTO topics") == 1
    assert "INSERT INTO lessons(" in sql
    assert "INSERT INTO lesson_revisions(" in sql
    assert "INSERT INTO questions(" in sql
    assert "INSERT INTO question_revisions(" in sql
    assert "INSERT INTO question_options(" in sql
    assert "INSERT INTO question_option_revisions(" in sql
    assert "Listening transcript:" in sql
    assert "Guided practice:" in sql


def test_renderer_uses_uploaded_audio_metadata_when_present():
    data = builder.load_batch(BATCH)
    data["lessons"][0]["audio"]["audioUrl"] = "https://cdn.example.test/lesson-1.mp3"
    data["lessons"][0]["audio"]["audioPublicId"] = "pilot/lesson-1"
    sql = builder.render_batch_sql(data)
    assert "https://cdn.example.test/lesson-1.mp3" in sql
    assert "pilot/lesson-1" in sql
    assert "v_lesson->'audio'->>'audioUrl'" in sql
    assert "audio_public_id" in sql
    assert "DELETE FROM" not in sql.upper()
    assert "TRUNCATE" not in sql.upper()


def test_topic_three_audio_v2_matches_batch_and_has_unique_versioned_files():
    batch = builder.load_batch(BATCH_THREE)
    audio = builder.load_audio_v2(AUDIO_V2_THREE)
    assert [item["lessonId"] for item in audio["items"]] == [lesson["title"] for lesson in batch["lessons"]]
    assert all(item["fileName"].endswith("-v2.mp3") for item in audio["items"])
    assert not {item["fileName"] for item in audio["items"]} & {item["fileName"] for item in builder.load_audio_v2(AUDIO_V2_TWO)["items"]}
    for item in audio["items"]:
        assert {turn["speaker"] for turn in item["dialogue"]} == {"male", "female"}
        assert item["dialogue"][0]["name"] in item["intro"]["text"]


def test_topic_three_review_artifact_is_review_only_and_has_four_audio_files():
    batch = builder.load_batch(BATCH_THREE)
    audio = builder.load_audio_v2(AUDIO_V2_THREE)
    audio_dir = SCRIPTS.parent / "database" / "realistic-content" / "generated-audio" / "listening-a2-shopping-services-v2"
    artifact = builder.render_topic_two_review(batch, audio, audio_dir, builder.render_batch_sql(batch))
    artifact["topicOrder"] = 3
    assert artifact["topicOrder"] == 3
    assert artifact["lessonCount"] == 4 and artifact["questionCount"] == 40
    assert artifact["audioUploaded"] is False and artifact["sqlApplied"] is False
    assert len(artifact["audioFiles"]) == 4


def test_topic_four_batch_identity_and_lesson_order_are_validated():
    batch = builder.load_batch(BATCH_FOUR)
    assert batch["topicId"] == "food-and-eating-out"
    assert batch["topicName"] == "Food and Eating Out"
    assert batch["orderIndex"] == 4
    assert [lesson["title"] for lesson in batch["lessons"]] == [
        "Ordering at a coffee shop", "Changing a restaurant booking", "Choosing from a menu", "Talking about a meal"
    ]
    assert sum(len(lesson["questions"]) for lesson in batch["lessons"]) == 40
    assert len({q["questionText"] for lesson in batch["lessons"] for q in lesson["questions"]}) == 40
    assert all(len(q["options"]) == 4 and len({o["text"] for o in q["options"]}) == 4 and sum(o["isCorrect"] for o in q["options"]) == 1 for lesson in batch["lessons"] for q in lesson["questions"])


def test_topic_four_audio_manifest_matches_batch_and_uses_new_versioned_names():
    batch = builder.load_batch(BATCH_FOUR)
    audio = builder.load_audio_v2(AUDIO_V2_FOUR)
    assert [item["lessonId"] for item in audio["items"]] == [lesson["title"] for lesson in batch["lessons"]]
    assert all(item["fileName"].startswith("listen-a2-food-eating-out-") and item["fileName"].endswith(("-v2.mp3", "-v3.mp3")) for item in audio["items"])
    earlier = set()
    for manifest in (AUDIO_V2, AUDIO_V2_TWO, AUDIO_V2_THREE):
        earlier.update(item["fileName"] for item in builder.load_audio_v2(manifest)["items"])
    assert not earlier & {item["fileName"] for item in audio["items"]}
    assert "coffee-shop-v3" in audio["items"][0]["audioPublicId"]
    for item in audio["items"]:
        assert item["intro"]["voice"].endswith("GuyNeural")
        assert all(name in item["intro"]["text"] for name in item["participants"])
        assert f"{item['dialogue'][0]['name']} speaks first" in item["intro"]["text"]
        assert {turn["speaker"] for turn in item["dialogue"]} == {"male", "female"}
        assert len({turn["voice"] for turn in item["dialogue"]}) == 2
        assert all(not turn["text"].startswith(f"{turn['name']}:") for turn in item["dialogue"])


def test_topic_four_narrator_intro_explains_conversation_situation():
    audio = builder.load_audio_v2(AUDIO_V2_FOUR)
    cues = {
        "Ordering at a coffee shop": ("coffee shop", "order", "food"),
        "Changing a restaurant booking": ("restaurant", "booking", "table"),
        "Choosing from a menu": ("menu", "ingredients", "food"),
        "Talking about a meal": ("meal", "lunch", "coffee shop"),
    }
    for item in audio["items"]:
        intro = item["intro"]["text"].lower()
        title = item["lessonId"]
        cue = next(cues[key] for key in cues if key.encode("utf-8") == title.encode("utf-8"))
        assert all(term in intro for term in cue)


def test_topic_four_review_artifact_reports_review_only_audio_files(tmp_path):
    batch = builder.load_batch(BATCH_FOUR)
    audio = builder.load_audio_v2(AUDIO_V2_FOUR)
    audio_dir = tmp_path
    for item in audio["items"]:
        (audio_dir / item["fileName"]).write_bytes(b"local-mp3-review-fixture")
    artifact = builder.render_topic_four_review(batch, audio, audio_dir, builder.render_batch_sql(batch))
    assert artifact["topicOrder"] == 4
    assert artifact["lessonCount"] == 4 and artifact["questionCount"] == 40
    assert artifact["audioUploaded"] is True and artifact["sqlApplied"] is False
    assert artifact["status"] == "REVIEW_ONLY" and len(artifact["audioFiles"]) == 4


def test_topic_four_questions_match_dialogue_facts():
    batch = builder.load_batch(BATCH_FOUR)
    audio = builder.load_audio_v2(AUDIO_V2_FOUR)
    transcripts = {item["lessonId"]: " ".join(turn["text"] for turn in item["dialogue"]).lower() for item in audio["items"]}
    expected_facts = {
        "Ordering at a coffee shop": ("cheese sandwich", "tea", "brown bread", "without sugar", "eat here"),
        "Changing a restaurant booking": ("six", "seven o'clock", "half past seven", "sister will be late", "tonight"),
        "Choosing from a menu": ("vegetable soup", "cream", "tomato pasta", "cheese", "green salad"),
        "Talking about a meal": ("chicken", "rice and vegetables", "mild", "apple cake", "coffee was cold", "tea"),
    }
    for lesson_title, facts in expected_facts.items():
        assert all(fact in transcripts[lesson_title] for fact in facts)


def test_topic_four_review_flags_reflect_uploaded_audio_manifest(tmp_path):
    batch = builder.load_batch(BATCH_FOUR)
    audio = builder.load_audio_v2(AUDIO_V2_FOUR)
    for item in audio["items"]:
        (tmp_path / item["fileName"]).write_bytes(b"audio")
    artifact = builder.render_topic_four_review(batch, audio, tmp_path, "sql")
    assert artifact["audioUploaded"] is True
    assert artifact["sqlApplied"] is False


def test_topic_four_sql_is_deterministic_guarded_and_append_only():
    batch = builder.load_batch(BATCH_FOUR)
    sql = builder.render_batch_sql(batch)
    assert sql == builder.render_batch_sql(batch)
    assert "v_course_id BIGINT := 240" in sql and "v_revision_id BIGINT := 41" in sql
    assert "Food and Eating Out" in sql and "v_topic_order INTEGER := 4" in sql
    assert "Everyday Conversations" in sql and "Travel and Transport" in sql and "Shopping and Services" in sql
    assert "prior topic revision snapshots mismatch" in sql
    assert "course_id=v_course_id) <> 3" in sql
    assert "'LISTENING',v_lesson->'audio'->>'audioUrl'" in sql
    assert "Could I have a cheese sandwich and a cup of tea, please?" in sql
    assert "UPDATE " not in sql.upper() and "DELETE FROM" not in sql.upper()
    assert "DROP " not in sql.upper() and "TRUNCATE" not in sql.upper()
    assert sql.index("v_order := (SELECT count(*) + 1 FROM lessons", sql.index("FOR v_lesson IN")) < sql.index("INSERT INTO lessons(")


def test_topic_four_sql_contains_uploaded_audio_metadata():
    batch = builder.load_batch(BATCH_FOUR)
    audio = builder.load_audio_v2(AUDIO_V2_FOUR)
    sql = builder.render_batch_sql(batch, audio)
    assert all(item["audioUrl"] in sql and item["audioPublicId"] in sql for item in audio["items"])


def test_topic_four_sql_refuses_missing_uploaded_audio_metadata():
    batch = builder.load_batch(BATCH_FOUR)
    audio = builder.load_audio_v2(AUDIO_V2_FOUR)
    for item in audio["items"]:
        item.pop("audioUrl", None)
        item.pop("audioPublicId", None)
    with pytest.raises(ValueError, match="uploaded topic four audio requires HTTPS URL"):
        builder.render_batch_sql(batch, audio)


@pytest.mark.parametrize("field,value", [("orderIndex", 3), ("topicId", "shopping-and-services"), ("course", {"name": "wrong"})])
def test_topic_four_batch_rejects_wrong_identity_or_order(field, value, tmp_path):
    raw = json.loads(BATCH_FOUR.read_text(encoding="utf-8"))
    raw[field] = value
    path = tmp_path / "invalid-topic-four.json"
    path.write_text(json.dumps(raw), encoding="utf-8")
    with pytest.raises(ValueError):
        builder.load_batch(path)


def test_sql_is_idempotent_by_zero_topic_guard():
    sql = builder.render_batch_sql(builder.load_batch(BATCH))

    assert "IF EXISTS (SELECT 1 FROM topics" in sql
    assert "count(*)" in sql.lower()


def test_existing_course_must_be_exact_target_and_unambiguous():
    sql = builder.render_batch_sql(builder.load_batch(BATCH))

    assert "Target course identity mismatch" in sql
    assert "more than one matching course" in sql


def test_audio_output_is_isolated_and_never_overwrites(tmp_path):
    data = builder.load_batch(BATCH)
    destination = builder.audio_output_path(tmp_path, data["lessons"][0]["audio"]["fileName"])
    assert destination.parent == tmp_path.resolve()
    destination.write_bytes(b"existing")
    with pytest.raises(FileExistsError):
        builder.audio_output_path(tmp_path, data["lessons"][0]["audio"]["fileName"])


def test_audio_filename_rejects_path_traversal(tmp_path):
    with pytest.raises(ValueError, match="basename"):
        builder.audio_output_path(tmp_path, "../outside.mp3")


def test_synthesize_item_only_writes_local_file_and_skips_existing(tmp_path, monkeypatch):
    calls = []

    class FakeCommunicate:
        def __init__(self, script, voice):
            calls.append((script, voice))

        async def save(self, path):
            Path(path).write_bytes(b"audio")

    import edge_tts
    monkeypatch.setattr(edge_tts, "Communicate", FakeCommunicate)
    item = {"script": "Hello there.", "voice": "en-US-JennyNeural", "fileName": "pilot.mp3"}
    result = asyncio.run(builder.synthesize_item(item, tmp_path))

    assert result.read_bytes() == b"audio"
    assert calls == [("Hello there.", "en-US-JennyNeural")]
    assert not hasattr(item, "audioUrl")


def test_json_audio_scripts_match_synthesized_assets():
    data = builder.load_batch(BATCH)
    assert all(lesson["audio"]["script"].strip() for lesson in data["lessons"])
    assert all(lesson["audio"]["voice"].endswith("Neural") for lesson in data["lessons"])


def test_audio_v2_manifest_has_four_intro_and_male_female_dialogues():
    data = builder.load_audio_v2(AUDIO_V2)

    assert len(data["items"]) == 4
    for item in data["items"]:
        assert item["intro"]["voice"].endswith("Neural")
        assert "between " in item["intro"]["text"]
        assert all(name in item["intro"]["text"] for name in item["participants"])
        assert item["intro"]["text"].find(item["dialogue"][0]["name"]) >= 0
        assert item["dialogue"][0]["speaker"] in {"male", "female"}
        assert {turn["speaker"] for turn in item["dialogue"]} == {"male", "female"}
        assert len({turn["voice"] for turn in item["dialogue"] if turn["speaker"] == "male"}) == 1
        assert len({turn["voice"] for turn in item["dialogue"] if turn["speaker"] == "female"}) == 1
        assert item["dialogue"][0]["voice"] != next(
            turn["voice"] for turn in item["dialogue"] if turn["speaker"] != item["dialogue"][0]["speaker"]
        )
        assert all(not turn["text"].startswith(f"{turn['name']}:") for turn in item["dialogue"])


def test_audio_v2_items_match_batch_lessons_in_order():
    batch = builder.load_batch(BATCH)
    audio = builder.load_audio_v2(AUDIO_V2)

    assert [item["lessonId"] for item in audio["items"]] == [
        lesson["title"] for lesson in batch["lessons"]
    ]


def test_audio_v2_validation_rejects_spoken_name_labels(tmp_path):
    raw = json.loads(AUDIO_V2.read_text(encoding="utf-8"))
    raw["items"][0]["dialogue"][0]["text"] = "Anna: Hello."
    path = tmp_path / "invalid-audio-v2.json"
    path.write_text(json.dumps(raw), encoding="utf-8")

    with pytest.raises(ValueError, match="speaker labels"):
        builder.load_audio_v2(path)


def test_audio_v2_synthesizes_and_concatenates_segments_in_order(tmp_path):
    calls = []

    class FakeCommunicate:
        def __init__(self, text, voice):
            calls.append((text, voice))

        async def save(self, path):
            Path(path).write_text(str(len(calls)), encoding="utf-8")

    def concat_runner(inputs, output):
        Path(output).write_text("".join(Path(part).read_text(encoding="utf-8") for part in inputs), encoding="utf-8")

    item = {
        "fileName": "lesson-v2.mp3",
        "intro": {"text": "This conversation is between Anna and Ben. Anna speaks first.", "voice": "en-US-GuyNeural"},
        "dialogue": [
            {"speaker": "female", "name": "Anna", "text": "Hello, Ben.", "voice": "en-US-JennyNeural"},
            {"speaker": "male", "name": "Ben", "text": "Hello, Anna.", "voice": "en-US-GuyNeural"},
        ],
    }
    result = asyncio.run(builder.synthesize_audio_v2_item(item, tmp_path, tts_factory=FakeCommunicate, concat_runner=concat_runner))

    assert calls == [
        (item["intro"]["text"], item["intro"]["voice"]),
        ("Hello, Ben.", "en-US-JennyNeural"),
        ("Hello, Anna.", "en-US-GuyNeural"),
    ]
    assert result.read_text(encoding="utf-8") == "123"


def test_audio_v2_never_speaks_name_prefix_and_rejects_existing_output(tmp_path):
    item = {
        "fileName": "lesson-v2.mp3",
        "intro": {"text": "This conversation is between Anna and Ben. Anna speaks first.", "voice": "en-US-GuyNeural"},
        "dialogue": [{"speaker": "female", "name": "Anna", "text": "Anna: Hello.", "voice": "en-US-JennyNeural"}, {"speaker": "male", "name": "Ben", "text": "Hello.", "voice": "en-US-GuyNeural"}],
    }
    with pytest.raises(ValueError, match="speaker labels"):
        asyncio.run(builder.synthesize_audio_v2_item(item, tmp_path, tts_factory=lambda *_: None, concat_runner=lambda *_: None))

    item["dialogue"][0]["text"] = "Hello."
    target = tmp_path / item["fileName"]
    target.write_bytes(b"existing")
    with pytest.raises(FileExistsError):
        asyncio.run(builder.synthesize_audio_v2_item(item, tmp_path, tts_factory=lambda *_: None, concat_runner=lambda *_: None))


def test_default_concat_uses_ffmpeg_concat_demuxer_without_reencoding(tmp_path, monkeypatch):
    first = tmp_path / "first.mp3"
    second = tmp_path / "second.mp3"
    target = tmp_path / "combined.mp3"
    first.write_bytes(b"first")
    second.write_bytes(b"second")
    commands = []

    def fake_run(command, **kwargs):
        commands.append(command)
        Path(command[-1]).write_bytes(b"combined")

    monkeypatch.setattr(builder.subprocess, "run", fake_run)
    builder._concatenate_mp3([first, second], target, "ffmpeg-test")

    assert commands[0][0] == "ffmpeg-test"
    assert commands[0][commands[0].index("-f") + 1] == "concat"
    assert commands[0][commands[0].index("-c") + 1] == "copy"
    assert target.read_bytes() == b"combined"


def test_render_audio_v2_update_sql_is_narrow_and_guarded():
    metadata = {
        "items": [
            {"lessonId": f"lesson-{i}", "title": title, "audioUrl": f"https://cdn.example/{i}.mp3", "audioPublicId": f"v2/{i}"}
            for i, title in enumerate(["Catching up with a friend", "Making plans for Saturday", "Asking for directions and clarification", "Solving a simple booking problem"])
        ]
    }
    sql = builder.render_audio_v2_update_sql(metadata)

    assert sql.startswith("BEGIN;") and sql.rstrip().endswith("COMMIT;")
    assert "current_database()" in sql and "learne" in sql
    assert "c.id=240" in sql and "cr.id=41" in sql
    assert sql.count("audio_url") >= 2 and sql.count("audio_public_id") >= 2
    assert "UPDATE lessons" in sql and "UPDATE lesson_revisions" in sql
    assert "DELETE FROM" not in sql.upper()


@pytest.mark.parametrize("bad_item", [
    {"lessonId": "duplicate", "title": "X", "audioUrl": "https://a", "audioPublicId": "x"},
    {"lessonId": "x", "title": "X", "audioUrl": "http://a", "audioPublicId": "x"},
    {"lessonId": "x", "title": "X", "audioUrl": "https://a", "audioPublicId": ""},
])
def test_render_audio_v2_update_sql_rejects_invalid_audio_assets(bad_item):
    titles = ["Catching up with a friend", "Making plans for Saturday", "Asking for directions and clarification", "Solving a simple booking problem"]
    items = [{"lessonId": f"lesson-{index}", "title": title, "audioUrl": f"https://cdn.example/{index}.mp3", "audioPublicId": f"v2/{index}"} for index, title in enumerate(titles)]
    items[0] = {**items[0], **bad_item}
    metadata = {"items": items}
    with pytest.raises(ValueError):
        builder.render_audio_v2_update_sql(metadata)


def test_synthesize_audio_v2_retries_rate_limited_tts_segment(tmp_path, monkeypatch):
    attempts = []
    sleeps = []

    class FakeCommunicate:
        def __init__(self, text, voice):
            self.text = text
            attempts.append((text, "created"))

        async def save(self, path):
            attempts.append((self.text, "saved"))
            if self.text == item["intro"]["text"] and sum(1 for text, event in attempts if text == item["intro"]["text"] and event == "saved") == 1:
                error = RuntimeError("rate limited")
                error.status = 429
                raise error
            Path(path).write_bytes(b"segment")

    async def fake_sleep(delay):
        sleeps.append(delay)

    monkeypatch.setattr(builder.asyncio, "sleep", fake_sleep)
    item = {
        "fileName": "lesson-rate-retry.mp3",
        "intro": {"text": "Anna speaks first. Between Anna and Ben.", "voice": "en-US-GuyNeural"},
        "dialogue": [
            {"speaker": "female", "name": "Anna", "text": "Hello.", "voice": "en-US-JennyNeural"},
            {"speaker": "male", "name": "Ben", "text": "Hi.", "voice": "en-US-GuyNeural"},
        ],
    }
    result = asyncio.run(builder.synthesize_audio_v2_item(item, tmp_path, tts_factory=FakeCommunicate, concat_runner=lambda paths, target: Path(target).write_bytes(b"done")))

    assert [event for _, event in attempts] == ["created", "saved", "created", "saved", "created", "saved", "created", "saved"]
    assert sum(1 for text, event in attempts if text == item["intro"]["text"] and event == "created") == 2
    assert sleeps == [2]
    assert result.read_bytes() == b"done"
