import json
import re
from pathlib import Path


SCRIPTS = Path(__file__).resolve().parent
BATCH_PATH = SCRIPTS.parent / "database" / "reading_batches" / "a2-reading-topic-5.json"
EXPECTED_COURSE = {
    "name": "A2 Reading: Everyday English",
    "teacherEmail": "doan.thu.trang@learne.local",
    "skill": "READING",
    "level": "A2",
}
EXPECTED_TOPIC = ("shopping-product-information", "Shopping and Product Information", 5)
EXPECTED_LESSONS = [
    ("product-label", "A Product Label"),
    ("small-shop-price-list", "A Small Shop Price List"),
    ("online-product-description", "An Online Product Description"),
    ("return-exchange-notice", "A Return or Exchange Notice"),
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


def load_batch():
    assert BATCH_PATH.is_file(), f"reading batch is missing: {BATCH_PATH}"
    return json.loads(BATCH_PATH.read_text(encoding="utf-8"))


def content_words(text):
    return {
        word.casefold().strip("'")
        for word in WORD_PATTERN.findall(text)
        if word.casefold().strip("'") not in STOP_WORDS
    }


def test_batch_has_topic_five_identity_and_four_required_product_scenarios():
    batch = load_batch()

    assert batch["course"] == EXPECTED_COURSE
    assert (batch["topicId"], batch["topicName"], batch["topicOrder"]) == EXPECTED_TOPIC
    assert [(lesson["lessonId"], lesson["title"]) for lesson in batch["lessons"]] == EXPECTED_LESSONS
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


def test_each_correct_answer_has_unique_exact_text_evidence():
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


def test_numeric_answers_come_from_explicit_evidence_and_price_comparison_shows_both_prices():
    batch = load_batch()

    for lesson in batch["lessons"]:
        for question in lesson["questions"]:
            answer_numbers = set(NUMBER_PATTERN.findall(question["correctAnswer"]))
            evidence_numbers = set(NUMBER_PATTERN.findall(question["evidenceExcerpt"]))
            assert answer_numbers <= evidence_numbers

    comparison = next(
        question
        for question in batch["lessons"][1]["questions"]
        if question["knowledgePoint"] == "price-comparison"
    )
    prices = re.findall(r"\$\d+(?:\.\d{2})?", comparison["evidenceExcerpt"])
    assert "less" in comparison["questionText"].casefold()
    assert len(prices) >= 2
    assert "Red mug | 300 ml | $4" in comparison["evidenceExcerpt"]
    assert "Blue mug | 300 ml | $5" in comparison["evidenceExcerpt"]
    assert comparison["correctAnswer"] == "The red mug"
    assert content_words(comparison["correctAnswer"]) <= content_words(comparison["evidenceExcerpt"])

    offer_price = next(
        question
        for question in batch["lessons"][1]["questions"]
        if question["knowledgePoint"] == "offer-price"
    )
    assert offer_price["correctAnswer"] == "$8"
    assert "Buy 2 blue mugs for $8 total" in offer_price["evidenceExcerpt"]

    lamp_questions = batch["lessons"][2]["questions"]
    height = next(question for question in lamp_questions if "How high" in question["questionText"])
    width = next(question for question in lamp_questions if "How wide" in question["questionText"])
    assert height["correctAnswer"] == "24 cm"
    assert "24 cm high" in height["evidenceExcerpt"]
    assert width["correctAnswer"] == "10 cm"
    assert "10 cm wide" in width["evidenceExcerpt"]


def test_offer_and_return_answers_keep_their_conditions_explicit():
    batch = load_batch()
    price_list = batch["lessons"][1]
    offer = next(
        question
        for question in price_list["questions"]
        if question["knowledgePoint"] == "offer-condition"
    )
    offer_evidence = offer["evidenceExcerpt"].casefold()
    assert all(value in offer_evidence for value in ("friday", "only", "blue mugs", "2", "$8"))

    notice = batch["lessons"][3]
    questions = {question["knowledgePoint"]: question for question in notice["questions"]}
    return_window = questions["return-window"]
    return_condition = questions["return-condition"]
    return_proof = questions["return-proof"]
    exchange_window = questions["exchange-window"]

    assert return_window["correctAnswer"] == "14 days"
    assert "within 14 days" in return_window["evidenceExcerpt"].casefold()
    assert "unused" in return_condition["evidenceExcerpt"].casefold()
    assert "original box" in return_condition["evidenceExcerpt"].casefold()
    assert "receipt" in return_proof["evidenceExcerpt"].casefold()
    assert return_proof["correctAnswer"] == "The receipt"
    assert exchange_window["correctAnswer"] == "7 days"
    assert "within 7 days of purchase" in exchange_window["evidenceExcerpt"].casefold()


def test_product_texts_are_fictional_and_short_a2_reading():
    batch = load_batch()

    for lesson in batch["lessons"]:
        passage = lesson["readingText"]
        words = WORD_PATTERN.findall(passage)
        sentences = [sentence for sentence in re.split(r"[.!?]+|\n+", passage) if sentence.strip()]

        assert passage.casefold().startswith("fictional practice")
        assert 40 <= len(words) <= 100
        assert 3 <= len(sentences) <= 12
        assert all(len(WORD_PATTERN.findall(sentence)) <= 20 for sentence in sentences)
