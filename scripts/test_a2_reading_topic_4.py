import json
import re
from pathlib import Path


SCRIPTS = Path(__file__).resolve().parent
BATCH_PATH = SCRIPTS.parent / "database" / "reading_batches" / "a2-reading-topic-4.json"
EXPECTED_COURSE = {
    "name": "A2 Reading: Everyday English",
    "teacherEmail": "doan.thu.trang@learne.local",
    "skill": "READING",
    "level": "A2",
}
EXPECTED_TOPIC = ("invitations-and-social-plans", "Invitations and Social Plans", 4)
EXPECTED_LESSONS = [
    ("birthday-invitation-reply", "A Birthday Invitation and Reply"),
    ("weekend-walk-plans", "Planning a Weekend Walk"),
    ("neighbourhood-event-message", "A Neighbourhood Event Message"),
    ("changing-social-plans", "Changing Social Plans"),
]
REQUIRED_SKILLS = {
    "purpose",
    "participants",
    "acceptance",
    "time-place",
    "sequence",
    "stated-reason",
    "audience",
    "practical-details",
}
STOP_WORDS = {
    "a", "an", "and", "are", "as", "at", "be", "because", "by", "can", "could",
    "did", "do", "does", "for", "from", "had", "has", "have", "he", "her", "here",
    "him", "his", "i", "if", "in", "is", "it", "its", "may", "me", "might", "must",
    "my", "no", "not", "of", "on", "or", "our", "she", "should", "so", "than", "that",
    "the", "their", "them", "there", "these", "they", "this", "those", "to", "us",
    "was", "we", "were", "what", "when", "where", "which", "who", "will", "with",
    "would", "you", "your",
}
WORD_PATTERN = re.compile(r"\b[\w'-]+\b")


def load_batch():
    assert BATCH_PATH.is_file(), f"reading batch is missing: {BATCH_PATH}"
    return json.loads(BATCH_PATH.read_text(encoding="utf-8"))


def content_words(text):
    return {
        word.casefold().strip("'")
        for word in WORD_PATTERN.findall(text)
        if word.casefold().strip("'") not in STOP_WORDS
    }


def test_batch_has_topic_four_identity_and_four_required_social_situations():
    batch = load_batch()

    assert batch["course"] == EXPECTED_COURSE
    assert (batch["topicId"], batch["topicName"], batch["topicOrder"]) == EXPECTED_TOPIC
    assert [
        (lesson["lessonId"], lesson["title"])
        for lesson in batch["lessons"]
    ] == EXPECTED_LESSONS
    assert set(batch) == {"course", "topicId", "topicName", "topicOrder", "lessons"}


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


def test_each_key_has_unique_exact_text_evidence_and_explanation():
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


def test_exchanges_are_short_a2_texts_with_explicit_speakers_and_chronology():
    batch = load_batch()

    for lesson in batch["lessons"]:
        passage = lesson["readingText"]
        words = WORD_PATTERN.findall(passage)
        sentences = [
            sentence
            for sentence in re.split(r"[.!?]+|\n+", passage)
            if sentence.strip()
        ]
        speakers = [
            speaker
            for speaker in re.findall(r"^([A-Z][A-Za-z'-]+):", passage, re.MULTILINE)
            if speaker not in {"From", "To", "Subject"}
        ]

        assert "fictional" in passage.casefold()
        assert 45 <= len(words) <= 90
        assert 3 <= len(sentences) <= 8
        assert all(len(WORD_PATTERN.findall(sentence)) <= 18 for sentence in sentences)
        assert len(speakers) >= 3
        assert len(set(speakers)) >= 2

    changed_plan = batch["lessons"][3]["readingText"].casefold()
    assert changed_plan.index("because") < changed_plan.index("instead")


def test_questions_cover_invitation_and_social_planning_comprehension():
    batch = load_batch()
    knowledge_points = {
        question["knowledgePoint"]
        for lesson in batch["lessons"]
        for question in lesson["questions"]
    }

    assert REQUIRED_SKILLS <= knowledge_points
