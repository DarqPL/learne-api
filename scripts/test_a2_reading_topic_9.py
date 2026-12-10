import copy
import json
import re
import sys
from pathlib import Path

import pytest


SCRIPTS = Path(__file__).resolve().parent
sys.path.insert(0, str(SCRIPTS))
BATCH_PATH = (
    SCRIPTS.parent
    / "database"
    / "reading_batches"
    / "a2-reading-topic-9.json"
)

try:
    import build_a2_reading_topic_9 as builder
except ModuleNotFoundError:
    builder = None

EXPECTED_COURSE = {
    "name": "A2 Reading: Everyday English",
    "teacherEmail": "doan.thu.trang@learne.local",
    "skill": "READING",
    "level": "A2",
}
EXPECTED_TOPIC = ("appointments-health-information", "Appointments and Health Information", 9)
EXPECTED_LESSONS = [
    ("appointment-confirmation", "An Appointment Confirmation", "appointment-confirmation-details"),
    ("clinic-opening-notice", "A Clinic Opening Notice", "clinic-hours-and-holiday-change"),
    ("community-health-event", "A Community Health Event Flyer", "community-event-registration"),
    ("service-counter-hours", "A Pharmacy Service Counter Notice", "service-counter-opening-hours"),
]
WORD_PATTERN = re.compile(r"\b[\w'-]+\b")
NUMBER_PATTERN = re.compile(r"\d+(?:\.\d+)?")
WEEKDAY_DATE_PATTERN = re.compile(
    r"\b(?:Monday|Tuesday|Wednesday|Thursday|Friday|Saturday|Sunday), "
    r"\d{1,2} (?:January|February|March|April|May|June|July|August|September|October|November|December) "
    r"2026\b"
)
TIME_PATTERN = re.compile(r"\b(?:[01]\d|2[0-3]):[0-5]\d\b")
PROHIBITED_MEDICAL_PATTERN = re.compile(
    r"\b(?:diagnos(?:e|is|ed|ing)|treat(?:ment|ing|ed)?|symptoms?|dosages?|doses?|"
    r"medicat(?:ion|e|ed|ing)|prescriptions?|emergenc(?:y|ies)|ambulance|medical advice)\b",
    re.IGNORECASE,
)
STOP_WORDS = {
    "a", "an", "and", "are", "as", "at", "be", "because", "by", "can", "could",
    "did", "do", "does", "for", "from", "had", "has", "have", "he", "her", "here",
    "him", "his", "i", "if", "in", "is", "it", "its", "may", "me", "might", "must",
    "my", "no", "not", "of", "on", "or", "our", "she", "should", "so", "than", "that",
    "the", "their", "them", "there", "these", "they", "this", "those", "to", "us",
    "was", "we", "were", "what", "when", "where", "which", "who", "will", "with",
    "would", "you", "your",
}


def load_batch():
    assert BATCH_PATH.is_file(), f"reading batch is missing: {BATCH_PATH}"
    return json.loads(BATCH_PATH.read_text(encoding="utf-8"))


def content_words(text):
    return {
        word.casefold().strip("'")
        for word in WORD_PATTERN.findall(text)
        if word.casefold().strip("'") not in STOP_WORDS
    }


def test_batch_has_topic_nine_identity_and_four_required_contexts():
    batch = load_batch()

    assert builder is not None, "topic-9 reading validator has not been implemented"
    assert builder.validate_reading_batch(batch) == batch
    assert batch["course"] == EXPECTED_COURSE
    assert (batch["topicId"], batch["topicName"], batch["topicOrder"]) == EXPECTED_TOPIC
    assert [
        (lesson["lessonId"], lesson["title"], lesson["situation"])
        for lesson in batch["lessons"]
    ] == EXPECTED_LESSONS
    assert set(batch) == {"course", "topicId", "topicName", "topicOrder", "lessons"}

    for lesson in batch["lessons"]:
        passage = lesson["readingText"]
        assert passage.casefold().startswith("fictional practice")
        words = WORD_PATTERN.findall(passage)
        assert 40 <= len(words) <= 100
        sentences = [sentence for sentence in re.split(r"[.!?]+|\n+", passage) if sentence.strip()]
        assert 3 <= len(sentences) <= 12
        assert all(len(WORD_PATTERN.findall(sentence)) <= 20 for sentence in sentences)


def test_each_question_has_four_distinct_options_and_one_matching_key():
    batch = load_batch()
    questions = [question for lesson in batch["lessons"] for question in lesson["questions"]]

    assert len(batch["lessons"]) == 4
    assert len(questions) == 40
    assert len({question["questionText"].strip().casefold() for question in questions}) == 40

    for lesson in batch["lessons"]:
        assert len(lesson["questions"]) == 10
        correct_positions = set()
        for question in lesson["questions"]:
            options = question["options"]
            assert len(options) == 4
            assert len({option["text"].strip().casefold() for option in options}) == 4
            assert sum(option["isCorrect"] is True for option in options) == 1
            assert [option["text"] for option in options if option["isCorrect"]] == [
                question["correctAnswer"]
            ]
            assert question["difficulty"] == "A2"
            correct_positions.add(next(i for i, option in enumerate(options) if option["isCorrect"]))
        assert len(correct_positions) >= 3


def test_each_correct_answer_has_unique_explicit_passage_evidence():
    batch = load_batch()

    for lesson in batch["lessons"]:
        for question in lesson["questions"]:
            passage = lesson["readingText"]
            evidence = question["evidenceExcerpt"]
            answer_words = content_words(question["correctAnswer"])

            assert evidence.strip()
            assert passage.count(evidence) == 1
            assert evidence in question["explanation"]
            assert answer_words
            assert answer_words <= content_words(evidence)
            assert answer_words <= content_words(question["explanation"])
            assert set(NUMBER_PATTERN.findall(question["correctAnswer"])) <= set(
                NUMBER_PATTERN.findall(evidence)
            )


def test_every_context_has_a_clear_date_and_time_question():
    batch = load_batch()

    for lesson in batch["lessons"]:
        passage = lesson["readingText"]
        assert WEEKDAY_DATE_PATTERN.search(passage)
        assert TIME_PATTERN.search(passage)
        assert any(
            {"date", "time", "hours", "deadline", "opens", "closes"}.intersection(
                question["knowledgePoint"].casefold().split("_")
            )
            and (WEEKDAY_DATE_PATTERN.search(question["correctAnswer"])
                 or TIME_PATTERN.search(question["correctAnswer"]))
            for question in lesson["questions"]
        )


def test_reading_content_stays_in_non_diagnostic_administrative_scope():
    batch = load_batch()

    for lesson in batch["lessons"]:
        parts = [lesson["readingText"]]
        for question in lesson["questions"]:
            parts.extend(
                [
                    question["questionText"],
                    question["correctAnswer"],
                    question["evidenceExcerpt"],
                    question["explanation"],
                ]
            )
            parts.extend(option["text"] for option in question["options"])
        content = "\n".join(parts)
        assert PROHIBITED_MEDICAL_PATTERN.search(content) is None
        assert not re.search(r"\b(?:insurance|healthcare system|medical record)\b", content, re.I)
        assert "@" not in content
        assert not re.search(r"\b\d{3}[- ]\d{3,}\b", content)


@pytest.mark.parametrize(
    "unsafe_text",
    [
        "This notice explains a diagnosis.",
        "Take two tablets as treatment.",
        "Call an ambulance in an emergency.",
    ],
)
def test_validator_rejects_prohibited_medical_content(unsafe_text):
    assert builder is not None, "topic-9 reading validator has not been implemented"
    batch = copy.deepcopy(load_batch())
    batch["lessons"][0]["readingText"] += f" {unsafe_text}"

    with pytest.raises(ValueError, match="prohibited medical content"):
        builder.validate_reading_batch(batch)
