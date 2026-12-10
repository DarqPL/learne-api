import json
import re
from pathlib import Path


SCRIPTS = Path(__file__).resolve().parent
BATCH_PATH = SCRIPTS.parent / "database" / "reading_batches" / "a2-reading-topic-3.json"
EXPECTED_COURSE = {
    "name": "A2 Reading: Everyday English",
    "teacherEmail": "doan.thu.trang@learne.local",
    "skill": "READING",
    "level": "A2",
}
EXPECTED_TOPIC = ("timetables-and-schedules", "Timetables and Schedules", 3)
EXPECTED_LESSONS = [
    ("weekly-class-timetable", "A Weekly Class Timetable", "Day|Class|Start time|Room", (0,)),
    ("museum-visit-schedule", "Museum Visit Schedule", "Period|Opening time|Tour time|Meeting point", (0,)),
    ("local-bus-day-schedule", "A Local Bus Day Schedule", "Stop|Direction|Departure time", (0, 2)),
    ("club-activities-calendar", "Club Activities Calendar", "Date|Time|Activity|Place", (0, 1)),
]
REQUIRED_SKILLS = {
    "finding-information",
    "comparing-entries",
    "sequence",
    "schedule-change",
}


def load_batch():
    return json.loads(BATCH_PATH.read_text(encoding="utf-8"))


def parse_table(reading_text):
    rows = [
        [cell.strip() for cell in line.split("|")]
        for line in reading_text.splitlines()
        if "|" in line
    ]
    return rows[0], rows[1:]


def test_batch_has_topic_three_identity_and_four_schedule_contexts():
    batch = load_batch()

    assert batch["course"] == EXPECTED_COURSE
    assert (batch["topicId"], batch["topicName"], batch["topicOrder"]) == EXPECTED_TOPIC
    assert [
        (lesson["lessonId"], lesson["title"])
        for lesson in batch["lessons"]
    ] == [(lesson_id, title) for lesson_id, title, _, _ in EXPECTED_LESSONS]


def test_each_schedule_has_ten_questions_and_four_distinct_options_with_one_key():
    batch = load_batch()
    all_questions = set()

    assert len(batch["lessons"]) == 4
    for lesson in batch["lessons"]:
        assert len(lesson["questions"]) == 10
        for question in lesson["questions"]:
            normalized_question = question["questionText"].strip().casefold()
            assert normalized_question not in all_questions
            all_questions.add(normalized_question)
            options = question["options"]
            assert len(options) == 4
            assert len({option["text"].strip().casefold() for option in options}) == 4
            assert sum(option["isCorrect"] is True for option in options) == 1
            assert [option["text"] for option in options if option["isCorrect"]] == [
                question["correctAnswer"]
            ]
            assert question["difficulty"] == "A2"


def test_every_key_has_unique_exact_row_or_notice_evidence():
    batch = load_batch()

    for lesson in batch["lessons"]:
        reading_text = lesson["readingText"]
        for question in lesson["questions"]:
            evidence = question["evidenceExcerpt"]
            answer = question["correctAnswer"]
            explanation = question["explanation"]
            assert evidence in reading_text
            assert reading_text.count(evidence) == 1
            assert answer.casefold() in evidence.casefold()
            assert answer.casefold() in explanation.casefold()


def test_tables_have_clear_unique_labels_and_consistent_nonempty_rows():
    batch = load_batch()

    for lesson, (_, title, expected_header, key_columns) in zip(
        batch["lessons"], EXPECTED_LESSONS
    ):
        header, rows = parse_table(lesson["readingText"])
        assert lesson["title"] == title
        assert "|".join(header) == expected_header
        assert len(header) == len(set(header))
        assert len(rows) >= 4
        assert all(len(row) == len(header) for row in rows)
        assert all(all(cell for cell in row) for row in rows)
        keys = [tuple(row[index] for index in key_columns) for row in rows]
        assert len(keys) == len(set(keys))


def test_schedule_questions_cover_lookup_comparison_sequence_and_stated_change():
    batch = load_batch()
    skills = {
        question["knowledgePoint"]
        for lesson in batch["lessons"]
        for question in lesson["questions"]
    }

    assert REQUIRED_SKILLS <= skills


def test_weekly_comparison_names_the_usual_timetable_despite_temporary_change():
    batch = load_batch()
    question = batch["lessons"][0]["questions"][4]

    assert "usual timetable" in question["questionText"].casefold()
    assert question["correctAnswer"] == "10:00"
    assert "usual timetable" in question["explanation"].casefold()


def test_fictional_schedules_do_not_refer_to_live_services_or_unspecified_time_zones():
    batch = load_batch()
    all_text = "\n".join(lesson["readingText"] for lesson in batch["lessons"]).casefold()

    assert "fictional" in all_text
    assert not re.search(r"\b(?:real-time|live timetable|actual service)\b", all_text)
    assert not re.search(r"\b(?:utc|gmt|est|pst|cet|cst)\b", all_text)
