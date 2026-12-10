import json
import re
from pathlib import Path


BATCH_PATH = (
    Path(__file__).resolve().parent.parent
    / "database"
    / "reading_batches"
    / "a2-reading-topic-7.json"
)
EXPECTED_COURSE = {
    "name": "A2 Reading: Everyday English",
    "teacherEmail": "doan.thu.trang@learne.local",
    "skill": "READING",
    "level": "A2",
}
EXPECTED_TOPIC = ("homes-neighbourhoods", "Homes and Neighbourhoods", 7)
EXPECTED_LESSONS = [
    ("room-rental-description", "A Room Rental Description"),
    ("neighbourhood-information-page", "A Neighbourhood Information Page"),
    ("directions-to-community-location", "Directions to a Community Location"),
    ("neighbourhood-noticeboard", "A Neighbourhood Noticeboard"),
]
WORD_PATTERN = re.compile(r"\b[\w'-]+\b")
NUMBER_PATTERN = re.compile(r"\d+(?:\.\d+)?")
STOP_WORDS = {
    "a", "an", "and", "are", "as", "at", "be", "because", "by", "can", "could",
    "did", "do", "does", "for", "from", "had", "has", "have", "he", "her", "here",
    "him", "his", "i", "if", "in", "is", "it", "its", "may", "me", "might", "must",
    "my", "no", "not", "of", "on", "or", "our", "she", "should", "so", "than", "that",
    "the", "their", "them", "there", "these", "they", "this", "those", "to", "us",
    "was", "we", "were", "what", "when", "where", "which", "who", "will", "with",
    "would", "you", "your",
}
EXCLUSIONARY_HOUSING_PATTERN = re.compile(
    r"\b(?:adults only|men only|women only|single people only|married couples only|"
    r"families only|no children|no foreigners)\b",
    re.IGNORECASE,
)
HOUSING_LEGAL_ADVICE_PATTERN = re.compile(
    r"\b(?:tenant rights|eviction|legal advice|lease law|tenancy law)\b",
    re.IGNORECASE,
)


def load_batch():
    assert BATCH_PATH.is_file(), f"reading batch is missing: {BATCH_PATH}"
    return json.loads(BATCH_PATH.read_text(encoding="utf-8"))


def content_words(text):
    return {
        word.casefold().strip("'")
        for word in WORD_PATTERN.findall(text)
        if word.casefold().strip("'") not in STOP_WORDS
    }


def test_batch_has_topic_seven_identity_and_four_required_reading_genres():
    batch = load_batch()

    assert batch["course"] == EXPECTED_COURSE
    assert (batch["topicId"], batch["topicName"], batch["topicOrder"]) == EXPECTED_TOPIC
    assert [(lesson["lessonId"], lesson["title"]) for lesson in batch["lessons"]] == (
        EXPECTED_LESSONS
    )
    assert set(batch) == {"course", "topicId", "topicName", "topicOrder", "lessons"}
    for lesson in batch["lessons"]:
        assert lesson["readingText"].casefold().startswith("fictional practice")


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


def test_each_correct_answer_has_unique_exact_passage_evidence():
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


def test_route_steps_name_the_start_landmarks_and_destination_in_order():
    batch = load_batch()
    route = batch["lessons"][2]
    steps = re.findall(r"^Step (\d+): (.+)$", route["readingText"], re.MULTILINE)

    assert [int(number) for number, _ in steps] == [1, 2, 3]
    assert "maple square" in steps[0][1].casefold()
    assert "oak bakery" in steps[0][1].casefold()
    assert "after oak bakery" in steps[1][1].casefold()
    assert "red post office" in steps[1][1].casefold()
    assert "pine street" in steps[2][1].casefold()
    assert "community hall" in steps[2][1].casefold()

    sequence_question = next(
        question for question in route["questions"]
        if question["knowledgePoint"] == "route-sequence"
    )
    assert sequence_question["questionText"] == "What should you do after Oak Bakery?"
    assert sequence_question["correctAnswer"] == "Turn left at the Red Post Office"
    assert sequence_question["evidenceExcerpt"] == steps[1][1]


def test_room_description_uses_neutral_features_without_housing_legal_advice():
    batch = load_batch()
    room_text = batch["lessons"][0]["readingText"]

    assert "bedrooms" in room_text.casefold()
    assert "kitchen" in room_text.casefold()
    assert EXCLUSIONARY_HOUSING_PATTERN.search(room_text) is None
    assert HOUSING_LEGAL_ADVICE_PATTERN.search(room_text) is None
