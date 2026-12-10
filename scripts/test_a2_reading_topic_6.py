import json
import re
from pathlib import Path


SCRIPTS = Path(__file__).resolve().parent
BATCH_PATH = SCRIPTS.parent / "database" / "reading_batches" / "a2-reading-topic-6.json"
EXPECTED_COURSE = {
    "name": "A2 Reading: Everyday English",
    "teacherEmail": "doan.thu.trang@learne.local",
    "skill": "READING",
    "level": "A2",
}
EXPECTED_TOPIC = ("food-menus-recipes", "Food, Menus, and Recipes", 6)
EXPECTED_LESSONS = [
    ("cafe-menu", "A Café Menu"),
    ("simple-recipe-card", "A Simple Recipe Card"),
    ("food-fair-information-sheet", "A Food Fair Information Sheet"),
    ("lunch-message-dietary-preferences", "A Lunch Message with Dietary Preferences"),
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
UNSAFE_FOOD_TERMS = re.compile(
    r"\b(?:allerg(?:y|ies|ic)|medical|nutrition|vitamin|temperature|degrees|"
    r"cook(?:ing)?|boil|fry|bake|oven|knife|burn|raw)\b|hot oil|safe to eat",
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


def test_batch_has_topic_six_identity_and_four_required_food_reading_genres():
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


def test_recipe_steps_are_ordered_and_sequence_answers_match_the_next_step():
    batch = load_batch()
    recipe = batch["lessons"][1]
    steps = re.findall(r"^Step (\d+): (.+)$", recipe["readingText"], re.MULTILINE)

    assert [int(number) for number, _ in steps] == [1, 2, 3, 4]
    assert "yogurt" in steps[0][1].casefold()
    assert "banana and berries" in steps[1][1].casefold()
    assert "oats" in steps[2][1].casefold()
    assert "mix" in steps[3][1].casefold()

    sequence_question = next(
        question for question in recipe["questions"]
        if question["knowledgePoint"] == "recipe-sequence"
        and "after the yogurt" in question["questionText"].casefold()
    )
    assert sequence_question["correctAnswer"] == "Banana and berries"
    assert sequence_question["evidenceExcerpt"] == "Step 2: Add banana and berries."
    assert "Step 1:" in recipe["readingText"].split(sequence_question["evidenceExcerpt"])[0]


def test_menu_and_food_fair_use_explicit_prices_and_opening_times():
    batch = load_batch()
    menu = batch["lessons"][0]
    comparison = next(
        question for question in menu["questions"]
        if question["knowledgePoint"] == "menu-price-comparison"
    )
    assert comparison["correctAnswer"] == "The apple-oat cup"
    assert "$3" in comparison["evidenceExcerpt"]
    assert "$4" in comparison["evidenceExcerpt"]
    assert "costs less" in comparison["questionText"].casefold()

    fair = batch["lessons"][2]
    start = next(
        question for question in fair["questions"]
        if question["knowledgePoint"] == "fair-opening-time"
    )
    end = next(
        question for question in fair["questions"]
        if question["knowledgePoint"] == "fair-closing-time"
    )
    assert start["correctAnswer"] == "10:00"
    assert "opens at 10:00" in start["evidenceExcerpt"].casefold()
    assert end["correctAnswer"] == "15:00"
    assert "closes at 15:00" in end["evidenceExcerpt"].casefold()


def test_food_fair_noon_question_asks_for_the_stall_opening_at_noon():
    batch = load_batch()
    fair = batch["lessons"][2]
    matches = [
        question for question in fair["questions"]
        if question["knowledgePoint"] == "fair-stall-details"
        and "12:00" in question["evidenceExcerpt"]
    ]

    assert len(matches) == 1
    assert matches[0]["questionText"].casefold() == "which stall opens at 12:00?"
    assert matches[0]["correctAnswer"] == "The bread stall"


def test_lunch_text_is_only_a_stated_preference_with_a_clear_response():
    batch = load_batch()
    lunch = batch["lessons"][3]
    questions = {
        question["questionText"]: question
        for question in lunch["questions"]
    }

    preference = questions["What kind of lunch does Mia prefer?"]
    assert preference["correctAnswer"] == "Without meat"
    assert "I prefer lunch without meat." in preference["evidenceExcerpt"]

    response = questions["What can Leo bring for lunch?"]
    assert response["correctAnswer"] == "A rice and bean bowl without cheese"
    assert "I can bring a rice and bean bowl without cheese." in response["evidenceExcerpt"]

    confirmation = questions["Does Mia agree with Leo's meal idea?"]
    assert confirmation["correctAnswer"] == "Yes, that is good"
    assert "Yes, that is good." in confirmation["evidenceExcerpt"]


def test_batch_contains_no_medical_nutrition_or_food_safety_claims():
    batch = load_batch()
    all_text = json.dumps(batch, ensure_ascii=False)

    assert UNSAFE_FOOD_TERMS.search(all_text) is None
