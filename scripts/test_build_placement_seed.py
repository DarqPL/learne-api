import copy
import json
import sys
from collections import Counter
from pathlib import Path

import pytest


SCRIPTS = Path(__file__).resolve().parent
sys.path.insert(0, str(SCRIPTS))
MANIFEST_PATH = SCRIPTS.parent / "database" / "realistic-content" / "placement-listening-manifest.json"

try:
    import build_placement_seed as builder
except ModuleNotFoundError:
    builder = None


LEVELS = ("A1", "A2", "B1", "B2", "C1", "C2")
SKILLS = ("VOCABULARY", "GRAMMAR", "READING", "LISTENING")
MIN_LISTENING_WORDS = {
    "A1": 35,
    "A2": 60,
    "B1": 90,
    "B2": 120,
    "C1": 150,
    "C2": 180,
}
MIN_READING_WORDS = {
    "A1": 14,
    "A2": 25,
    "B1": 55,
    "B2": 75,
    "C1": 90,
    "C2": 95,
}


def get_builder():
    assert builder is not None, "placement seed builder has not been implemented"
    return builder


def load_manifest():
    return json.loads(MANIFEST_PATH.read_text(encoding="utf-8"))


def uploaded_items():
    items = copy.deepcopy(load_manifest()["items"])
    for item in items:
        item["audioPublicId"] = f"learne/listening-audio/{Path(item['fileName']).stem}"
        item["audioUrl"] = (
            "https://res.cloudinary.com/example/video/upload/v1/"
            f"learne/listening-audio/{Path(item['fileName']).stem}.mp3"
        )
    return items


def manifest_items():
    return load_manifest()["items"]


def lessons():
    return get_builder().build_lessons(uploaded_items())


def test_manifest_has_one_upload_target_per_cefr_level():
    manifest = load_manifest()

    assert manifest["cloudinaryFolder"] == "learne/listening-audio"
    items = manifest["items"]
    assert len(items) == 6
    assert [item["courseLevel"] for item in items] == list(LEVELS)
    assert len({item["fileName"] for item in items}) == 6
    assert len({item["id"] for item in items}) == 6


def test_bank_covers_all_twenty_four_skill_level_cells_with_three_items_each():
    bank = lessons()

    assert len(bank) == 24
    cells = {(lesson["skillType"], lesson["cefrLevel"]): lesson for lesson in bank}
    assert set(cells) == {(skill, level) for skill in SKILLS for level in LEVELS}
    assert all(len(lesson["questions"]) == 3 for lesson in bank)
    assert sum(len(lesson["questions"]) for lesson in bank) == 72
    assert len({lesson["title"] for lesson in bank}) == 24
    assert len({question["questionText"] for lesson in bank for question in lesson["questions"]}) == 72


def test_each_question_has_four_distinct_options_and_exactly_one_matching_correct_answer():
    for lesson in lessons():
        for question in lesson["questions"]:
            assert question["type"] == get_builder().QUESTION_TYPE
            assert len(question["options"]) == 4
            option_texts = [option["text"] for option in question["options"]]
            assert len(set(option_texts)) == 4
            correct = [option for option in question["options"] if option["correct"]]
            assert len(correct) == 1
            assert question["correctAnswer"] == correct[0]["text"]
            assert question["explanation"].strip()
            assert question["knowledgePoint"].strip()


def test_correct_option_position_varies_evenly_across_the_bank():
    positions = Counter()
    for lesson in lessons():
        for question in lesson["questions"]:
            positions[next(index for index, option in enumerate(question["options"]) if option["correct"])] += 1

    assert positions == Counter({0: 18, 1: 18, 2: 18, 3: 18})


def test_questions_carry_authoritative_skill_level_and_knowledge_point_metadata():
    for lesson in lessons():
        assert lesson["skillType"] in SKILLS
        assert lesson["cefrLevel"] in LEVELS
        for question in lesson["questions"]:
            assert question["skillType"] == lesson["skillType"]
            assert question["cefrLevel"] == lesson["cefrLevel"]
            assert question["knowledgePoint"] == question["knowledgePoint"].strip()
            assert 0 < len(question["knowledgePoint"]) <= 255


def test_listening_lessons_reference_uploaded_managed_audio_per_level():
    items_by_level = {item["courseLevel"]: item for item in uploaded_items()}
    listening_lessons = [lesson for lesson in lessons() if lesson["skillType"] == "LISTENING"]

    assert len(listening_lessons) == 6
    assert {lesson["cefrLevel"] for lesson in listening_lessons} == set(LEVELS)
    for lesson in listening_lessons:
        item = items_by_level[lesson["cefrLevel"]]
        assert lesson["audioUrl"] == item["audioUrl"]
        assert lesson["audioPublicId"] == item["audioPublicId"]
        assert lesson["audioPublicId"].startswith("learne/listening-audio/")
        assert lesson["audioUrl"].startswith("https://")


def test_every_listening_question_cell_uses_its_level_clip():
    for lesson in lessons():
        if lesson["skillType"] != "LISTENING":
            continue
        assert lesson["audioPublicId"]
        for question in lesson["questions"]:
            assert question["audioPublicId"] == lesson["audioPublicId"]


def test_listening_transcripts_and_reading_passages_grow_with_cefr_level():
    items_by_level = {item["courseLevel"]: item for item in uploaded_items()}
    for level, item in items_by_level.items():
        assert len(item["transcript"].split()) >= MIN_LISTENING_WORDS[level], level

    for lesson in lessons():
        if lesson["skillType"] != "READING":
            continue
        for question in lesson["questions"]:
            blocks = [block for block in question["questionText"].split("\n\n") if block.strip()]
            if blocks[0].lower().startswith("read the"):
                blocks = blocks[1:]
            passage = " ".join(blocks[:-1])
            assert len(passage.split()) >= MIN_READING_WORDS[lesson["cefrLevel"]], lesson["cefrLevel"]


def test_incomplete_cell_fails_validation_and_names_the_missing_cell():
    bank = copy.deepcopy(lessons())
    vocabulary_a1 = next(
        lesson for lesson in bank if lesson["skillType"] == "VOCABULARY" and lesson["cefrLevel"] == "A1"
    )
    vocabulary_a1["questions"].pop()

    with pytest.raises(ValueError, match="VOCABULARY A1"):
        get_builder().validate_bank(bank, uploaded_items())


def test_missing_lesson_cell_fails_validation():
    bank = [lesson for lesson in copy.deepcopy(lessons()) if lesson["skillType"] != "GRAMMAR" or lesson["cefrLevel"] != "C2"]

    with pytest.raises(ValueError, match="GRAMMAR C2"):
        get_builder().validate_bank(bank, uploaded_items())


def test_missing_authored_cell_fails_with_a_named_error_instead_of_keyerror(monkeypatch):
    builder_module = get_builder()
    monkeypatch.delitem(builder_module.CELLS, ("GRAMMAR", "C2"))

    with pytest.raises(ValueError, match="missing placement fixture content for GRAMMAR C2"):
        builder_module.build_lessons(uploaded_items())


def test_render_sql_resolves_owner_at_apply_time_by_default():
    sql = get_builder().render_sql(lessons(), uploaded_items())

    assert '"ownerEmail": null' in sql
    assert "PLACEMENT_SEED_OWNER_MISSING" in sql
    assert "role = 'TEACHER' AND is_active" in sql
    assert "role = 'ADMIN' AND is_active" in sql
    # The dev teacher is only a preference, not a hard requirement.
    assert "IF v_teacher_id IS NULL THEN" in sql


def test_render_sql_pins_an_explicit_owner_email_when_provided():
    sql = get_builder().render_sql(lessons(), uploaded_items(), owner_email="ops-owner@example.com")

    assert '"ownerEmail": "ops-owner@example.com"' in sql
    assert "PLACEMENT_SEED_OWNER_MISSING" in sql


def test_committed_seed_sql_matches_renderer_output():
    committed = (SCRIPTS.parent / "database" / "seed-placement-bank.sql").read_text(encoding="utf-8")
    fresh_bank = get_builder().build_lessons(manifest_items())
    assert committed == get_builder().render_sql(fresh_bank, manifest_items())


def test_missing_or_unmanaged_listening_audio_is_rejected():
    items = uploaded_items()
    items[0]["audioUrl"] = ""
    with pytest.raises(ValueError, match="audio"):
        get_builder().build_lessons(items)

    items = uploaded_items()
    items[1]["audioPublicId"] = "someone-elses-bucket/clip"
    with pytest.raises(ValueError, match="managed"):
        get_builder().build_lessons(items)

    items = uploaded_items()
    items[2]["audioUrl"] = "https://example.test/fake.mp3"
    with pytest.raises(ValueError, match="Cloudinary"):
        get_builder().build_lessons(items)


def test_duplicate_option_or_wrong_correct_answer_is_rejected():
    bank = copy.deepcopy(lessons())
    question = bank[0]["questions"][0]
    question["options"][1]["text"] = question["options"][0]["text"]
    with pytest.raises(ValueError, match="distinct"):
        get_builder().validate_bank(bank, uploaded_items())

    bank = copy.deepcopy(lessons())
    question = bank[0]["questions"][0]
    question["correctAnswer"] = "not one of the options"
    with pytest.raises(ValueError, match="correctAnswer"):
        get_builder().validate_bank(bank, uploaded_items())


def test_sql_is_deterministic_additive_transactional_and_guarded_by_postflight_checks():
    bank = lessons()
    sql = get_builder().render_sql(bank, uploaded_items())

    assert sql == get_builder().render_sql(bank, uploaded_items())
    assert sql.count("BEGIN;") == 1
    assert sql.count("COMMIT;") == 1
    assert "TRUNCATE" not in sql.upper()
    assert "DELETE FROM" not in sql.upper()
    assert "doan.thu.trang@learne.local" in sql
    assert "Learne Placement Assessment Bank" in sql
    assert "is_placement_test" in sql
    assert "RAISE EXCEPTION" in sql
    assert "v_cell_count <> 24" in sql
    assert "published_at = NULL" in sql
    assert "v_option_violation_count <> 0" in sql
    assert "'HIDDEN'" in sql
    for lesson in bank:
        assert lesson["title"] in sql
        for question in lesson["questions"]:
            assert question["questionText"].split("\n", 1)[0][:40] in sql
    for item in uploaded_items():
        assert item["audioPublicId"] in sql
        assert item["audioUrl"] in sql


def test_sql_renderer_refuses_an_incomplete_bank():
    bank = copy.deepcopy(lessons())
    bank[0]["questions"].pop()

    with pytest.raises(ValueError, match="VOCABULARY A1"):
        get_builder().render_sql(bank, uploaded_items())
