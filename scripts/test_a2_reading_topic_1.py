import json
import re
from pathlib import Path


BATCH_PATH = (
    Path(__file__).resolve().parents[1]
    / "database"
    / "reading_batches"
    / "a2-reading-topic-1.json"
)
EXPECTED_SITUATIONS = [
    "meeting-a-friend",
    "family-visit",
    "course-task",
    "workplace-schedule-change",
]


def load_batch():
    assert BATCH_PATH.is_file(), f"reading batch is missing: {BATCH_PATH}"
    return json.loads(BATCH_PATH.read_text(encoding="utf-8"))


def test_batch_has_topic_one_and_four_required_lesson_situations():
    batch = load_batch()

    assert batch["topicOrder"] == 1
    assert batch["topicId"] == "everyday-messages-and-emails"
    assert batch["topicName"] == "Everyday Messages and Emails"
    assert [lesson["situation"] for lesson in batch["lessons"]] == EXPECTED_SITUATIONS
    assert len(batch["lessons"]) == 4
    assert all(len(lesson["questions"]) == 10 for lesson in batch["lessons"])
    assert set(batch) == {"course", "topicId", "topicName", "topicOrder", "lessons"}


def test_every_question_has_four_distinct_options_and_one_matching_key():
    batch = load_batch()

    questions = [question for lesson in batch["lessons"] for question in lesson["questions"]]
    assert len(questions) == 40
    assert len({question["questionText"] for question in questions}) == 40

    for question in questions:
        options = question["options"]
        assert len(options) == 4
        assert len({option["text"] for option in options}) == 4
        correct = [option["text"] for option in options if option["isCorrect"]]
        assert correct == [question["correctAnswer"]]


def test_each_answer_and_explanation_has_a_matching_passage_evidence_excerpt():
    batch = load_batch()

    for lesson in batch["lessons"]:
        passage = lesson["readingText"]
        for question in lesson["questions"]:
            evidence = question["evidenceExcerpt"]
            assert evidence.strip()
            assert evidence in passage
            assert evidence in question["explanation"]


def test_weekday_and_clock_time_keys_are_supported_by_their_evidence_excerpt():
    batch = load_batch()
    weekdays = re.compile(r"\b(?:monday|tuesday|wednesday|thursday|friday|saturday|sunday)\b", re.I)
    clock_times = re.compile(r"\b(?:[01]?\d|2[0-3]):[0-5]\d\b")

    for lesson in batch["lessons"]:
        for question in lesson["questions"]:
            answer = question["correctAnswer"]
            evidence = question["evidenceExcerpt"]
            answer_weekdays = {value.lower() for value in weekdays.findall(answer)}
            evidence_weekdays = {value.lower() for value in weekdays.findall(evidence)}
            answer_times = set(clock_times.findall(answer))
            evidence_times = set(clock_times.findall(evidence))
            assert answer_weekdays <= evidence_weekdays
            assert answer_times <= evidence_times


def test_passages_are_short_a2_messages_and_keys_do_not_follow_one_position():
    batch = load_batch()

    assert batch["course"] == {
        "name": "A2 Reading: Everyday English",
        "teacherEmail": "doan.thu.trang@learne.local",
        "skill": "READING",
        "level": "A2",
    }

    for lesson in batch["lessons"]:
        passage = lesson["readingText"]
        words = re.findall(r"\b[\w'-]+\b", passage)
        sentences = [sentence for sentence in re.split(r"[.!?]+", passage) if sentence.strip()]
        assert 45 <= len(words) <= 90
        assert 3 <= len(sentences) <= 8
        assert all(len(re.findall(r"\b[\w'-]+\b", sentence)) <= 18 for sentence in sentences)

        correct_positions = {
            next(index for index, option in enumerate(question["options"]) if option["isCorrect"])
            for question in lesson["questions"]
        }
        assert len(correct_positions) >= 3


def test_batch_covers_vocabulary_reference_inference_and_sequence_questions():
    batch = load_batch()
    knowledge_points = {
        question["knowledgePoint"]
        for lesson in batch["lessons"]
        for question in lesson["questions"]
    }

    assert {"purpose", "reference", "simple-inference", "vocabulary-in-context"} <= knowledge_points
    assert knowledge_points & {"sequence", "next-step"}
