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
    / "a2-reading-topic-10.json"
)

try:
    import build_a2_reading_topic_10 as builder
except ModuleNotFoundError:
    builder = None

EXPECTED_COURSE = {
    "name": "A2 Reading: Everyday English",
    "teacherEmail": "doan.thu.trang@learne.local",
    "skill": "READING",
    "level": "A2",
}
EXPECTED_TOPIC = (
    "short-stories-personal-experiences",
    "Short Stories and Personal Experiences",
    10,
)
EXPECTED_LESSONS = [
    (
        "new-neighbours-first-week",
        "A New Neighbour's First Week",
        "new-neighbour-first-week",
    ),
    (
        "day-trip-that-changed",
        "A Day Trip That Changed",
        "day-trip-that-changed",
    ),
    (
        "learning-a-new-skill",
        "Learning a New Skill",
        "learning-a-new-skill",
    ),
    (
        "memorable-family-community-day",
        "A Memorable Family or Community Day",
        "memorable-family-community-day",
    ),
]
REQUIRED_SKILLS = {
    "main_idea",
    "explicit_detail",
    "event_sequence",
    "reference",
    "vocabulary_in_context",
    "supported_inference",
}
WORD_PATTERN = re.compile(r"\b[\w'-]+\b")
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


def test_batch_has_topic_ten_identity_and_four_required_stories():
    assert builder is not None, "topic-10 reading validator has not been implemented"
    batch = load_batch()

    assert builder.validate_reading_batch(batch) == batch
    assert batch["course"] == EXPECTED_COURSE
    assert (batch["topicId"], batch["topicName"], batch["topicOrder"]) == EXPECTED_TOPIC
    assert [
        (lesson["lessonId"], lesson["title"], lesson["situation"])
        for lesson in batch["lessons"]
    ] == EXPECTED_LESSONS
    assert set(batch) == {"course", "topicId", "topicName", "topicOrder", "lessons"}


def test_four_stories_are_short_connected_a2_narratives():
    batch = load_batch()

    for lesson in batch["lessons"]:
        passage = lesson["readingText"]
        assert passage.casefold().startswith("fictional practice story.")
        words = WORD_PATTERN.findall(passage)
        assert 40 <= len(words) <= 100
        sentences = [
            sentence
            for sentence in re.split(r"[.!?]+|\n+", passage)
            if sentence.strip()
        ]
        assert 4 <= len(sentences) <= 10
        assert all(len(WORD_PATTERN.findall(sentence)) <= 20 for sentence in sentences)


def test_each_question_has_four_distinct_options_one_key_and_unique_evidence():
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
            correct_positions.add(
                next(i for i, option in enumerate(options) if option["isCorrect"])
            )
            evidence = question["evidenceExcerpt"]
            assert evidence.strip()
            assert lesson["readingText"].count(evidence) == 1
            assert evidence in question["explanation"]
            if question["knowledgePoint"] == "supported_inference":
                assert content_words(question["correctAnswer"]) <= content_words(
                    question["explanation"]
                )
            else:
                assert content_words(question["correctAnswer"]) <= content_words(evidence)
        assert len(correct_positions) >= 3


def test_topic_covers_required_a2_reading_skills_and_supported_inference():
    batch = load_batch()
    covered_skills = {
        question["knowledgePoint"]
        for lesson in batch["lessons"]
        for question in lesson["questions"]
    }

    assert REQUIRED_SKILLS <= covered_skills
    for lesson in batch["lessons"]:
        inferences = [
            question
            for question in lesson["questions"]
            if question["knowledgePoint"] == "supported_inference"
        ]
        assert inferences
        for question in inferences:
            assert question["evidenceExcerpt"] in question["explanation"]
            assert content_words(question["correctAnswer"]) <= content_words(
                question["explanation"]
            )


def test_validator_accepts_an_explained_inference_paraphrase():
    assert builder is not None, "topic-10 reading validator has not been implemented"
    batch = copy.deepcopy(load_batch())
    question = next(
        question
        for question in batch["lessons"][0]["questions"]
        if question["knowledgePoint"] == "supported_inference"
    )
    paraphrase = "Sam and Lee were beginning to know each other"
    correct_option = next(option for option in question["options"] if option["isCorrect"])
    question["correctAnswer"] = paraphrase
    correct_option["text"] = paraphrase
    question["explanation"] = (
        f"{question['evidenceExcerpt']} Their repeated talks and shared walk show "
        "Sam and Lee were beginning to know each other."
    )

    assert builder.validate_reading_batch(batch) == batch


def test_validator_rejects_an_inference_not_supported_by_its_excerpt():
    assert builder is not None, "topic-10 reading validator has not been implemented"
    batch = copy.deepcopy(load_batch())
    question = next(
        question
        for question in batch["lessons"][0]["questions"]
        if question["knowledgePoint"] == "supported_inference"
    )
    correct_option = next(option for option in question["options"] if option["isCorrect"])
    question["correctAnswer"] = "because of a hidden reason"
    correct_option["text"] = question["correctAnswer"]
    question["explanation"] = question["evidenceExcerpt"]

    with pytest.raises(ValueError, match="answer is not supported by its text evidence"):
        builder.validate_reading_batch(batch)


def test_validator_rejects_personal_contact_details_in_a_story():
    assert builder is not None, "topic-10 reading validator has not been implemented"
    batch = copy.deepcopy(load_batch())
    batch["lessons"][0]["readingText"] = batch["lessons"][0]["readingText"].replace(
        "Fictional practice story. ",
        "Fictional practice story. reader@examplecom; ",
        1,
    )

    with pytest.raises(ValueError, match="personal contact details"):
        builder.validate_reading_batch(batch)
