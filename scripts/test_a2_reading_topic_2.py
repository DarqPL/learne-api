import json
import re
from pathlib import Path


BATCH_PATH = (
    Path(__file__).resolve().parents[1]
    / "database"
    / "reading_batches"
    / "a2-reading-topic-2.json"
)
EXPECTED_SITUATIONS = [
    "library-rules-opening-times",
    "community-centre-noticeboard",
    "public-transport-notices",
    "park-public-facility-signs",
]
WEEKDAYS = re.compile(
    r"\b(?:monday|tuesday|wednesday|thursday|friday|saturday|sunday)\b",
    re.IGNORECASE,
)
CLOCK_TIMES = re.compile(r"\b(?:[01]?\d|2[0-3]):[0-5]\d\b")
WORD_PATTERN = re.compile(r"\b[\w'-]+\b")
SENTENCE_PATTERN = re.compile(r"[.!?]+")
ANSWER_STOP_WORDS = {
    "a", "an", "and", "are", "as", "at", "be", "because", "by", "can", "for", "from",
    "in", "is", "it", "of", "on", "or", "should", "the", "they", "to", "will", "with",
}


def content_words(text):
    return {
        word.casefold().strip("'")
        for word in WORD_PATTERN.findall(text)
        if word.casefold().strip("'") not in ANSWER_STOP_WORDS
    }


def load_batch():
    assert BATCH_PATH.is_file(), f"reading batch is missing: {BATCH_PATH}"
    return json.loads(BATCH_PATH.read_text(encoding="utf-8"))


def test_batch_has_topic_two_identity_and_four_required_notice_situations():
    batch = load_batch()

    assert batch["course"] == {
        "name": "A2 Reading: Everyday English",
        "teacherEmail": "doan.thu.trang@learne.local",
        "skill": "READING",
        "level": "A2",
    }
    assert batch["topicId"] == "signs-and-public-notices"
    assert batch["topicName"] == "Signs and Public Notices"
    assert batch["topicOrder"] == 2
    assert [lesson["situation"] for lesson in batch["lessons"]] == EXPECTED_SITUATIONS
    assert len(batch["lessons"]) == 4
    assert all(len(lesson["questions"]) == 10 for lesson in batch["lessons"])
    assert set(batch) == {"course", "topicId", "topicName", "topicOrder", "lessons"}


def test_each_question_has_four_distinct_options_and_one_matching_correct_key():
    batch = load_batch()
    questions = [question for lesson in batch["lessons"] for question in lesson["questions"]]

    assert len(questions) == 40
    assert len({question["questionText"].strip().casefold() for question in questions}) == 40
    for question in questions:
        options = question["options"]
        assert len(options) == 4
        assert len({option["text"].strip().casefold() for option in options}) == 4
        assert sum(option["isCorrect"] is True for option in options) == 1
        assert [option["text"] for option in options if option["isCorrect"]] == [
            question["correctAnswer"]
        ]


def test_every_answer_is_linked_to_an_exact_excerpt_in_its_notice():
    batch = load_batch()

    for lesson in batch["lessons"]:
        for question in lesson["questions"]:
            evidence = question["evidenceExcerpt"]
            explanation = question["explanation"]
            assert evidence.strip()
            assert evidence in lesson["readingText"]
            assert evidence in explanation
            assert content_words(question["correctAnswer"]) <= content_words(explanation)


def test_weekday_and_clock_time_keys_are_present_in_their_evidence():
    batch = load_batch()

    for lesson in batch["lessons"]:
        for question in lesson["questions"]:
            answer = question["correctAnswer"]
            evidence = question["evidenceExcerpt"]
            answer_weekdays = {value.casefold() for value in WEEKDAYS.findall(answer)}
            evidence_weekdays = {value.casefold() for value in WEEKDAYS.findall(evidence)}
            answer_times = set(CLOCK_TIMES.findall(answer))
            evidence_times = set(CLOCK_TIMES.findall(evidence))
            assert answer_weekdays <= evidence_weekdays
            assert answer_times <= evidence_times


def test_notices_are_short_and_answer_positions_are_not_one_pattern():
    batch = load_batch()

    for lesson in batch["lessons"]:
        passage = lesson["readingText"]
        words = WORD_PATTERN.findall(passage)
        sentences = [sentence for sentence in SENTENCE_PATTERN.split(passage) if sentence.strip()]
        assert 45 <= len(words) <= 90
        assert 3 <= len(sentences) <= 8
        assert all(len(WORD_PATTERN.findall(sentence)) <= 18 for sentence in sentences)
        correct_positions = {
            next(index for index, option in enumerate(question["options"]) if option["isCorrect"])
            for question in lesson["questions"]
        }
        assert len(correct_positions) >= 3


def test_batch_covers_public_notice_reading_skills():
    batch = load_batch()
    knowledge_points = {
        question["knowledgePoint"]
        for lesson in batch["lessons"]
        for question in lesson["questions"]
    }

    assert {
        "purpose",
        "rule-permission",
        "audience",
        "time-place",
        "schedule-change",
        "vocabulary-in-context",
    } <= knowledge_points
