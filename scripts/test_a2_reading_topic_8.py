import json
import re
from pathlib import Path


BATCH_PATH = (
    Path(__file__).resolve().parent.parent
    / "database"
    / "reading_batches"
    / "a2-reading-topic-8.json"
)
EXPECTED_COURSE = {
    "name": "A2 Reading: Everyday English",
    "teacherEmail": "doan.thu.trang@learne.local",
    "skill": "READING",
    "level": "A2",
}
EXPECTED_TOPIC = ("study-work-texts", "Study and Work Texts", 8)
EXPECTED_LESSONS = [
    ("class-notice", "A Class Notice", "class-room-change-notice"),
    ("homework-instructions", "Homework Instructions", "homework-task-and-deadline"),
    ("team-message-at-work", "A Team Message at Work", "routine-task-sequence"),
    (
        "course-information-email",
        "A Staff or Course Information Email",
        "course-policy-and-schedule",
    ),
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


def question_for(lesson, knowledge_point):
    return next(
        question for question in lesson["questions"]
        if question["knowledgePoint"] == knowledge_point
    )


def test_batch_has_topic_eight_identity_and_four_required_contexts():
    batch = load_batch()

    assert batch["course"] == EXPECTED_COURSE
    assert (batch["topicId"], batch["topicName"], batch["topicOrder"]) == EXPECTED_TOPIC
    assert [(lesson["lessonId"], lesson["title"], lesson["situation"]) for lesson in batch["lessons"]] == (
        EXPECTED_LESSONS
    )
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


def test_notice_and_homework_questions_match_explicit_changes_and_deadline():
    batch = load_batch()
    notice, homework = batch["lessons"][:2]

    assert question_for(notice, "audience")["correctAnswer"] == "All learners in the Tuesday English class"
    assert question_for(notice, "new_start_time")["correctAnswer"] == "10:30"
    assert question_for(notice, "new_room")["correctAnswer"] == "Room 4"
    assert question_for(notice, "scope_of_change")["correctAnswer"] == "Only 12 May"
    assert question_for(homework, "task")["correctAnswer"] == "A page about a place you like in your town"
    assert question_for(homework, "deadline")["correctAnswer"] == "Thursday, 21 May"
    assert question_for(homework, "submission_action")["correctAnswer"] == "Give it to teacher Noor"
    assert question_for(homework, "submission_time")["correctAnswer"] == "Before class starts at 9:15"
    assert question_for(homework, "alternative_location")["correctAnswer"] == "The blue folder at the front desk"
    assert question_for(homework, "alternative_deadline")["correctAnswer"] == "By 9:15 on Friday, 22 May"


def test_work_sequence_and_course_policy_are_stated_in_their_texts():
    batch = load_batch()
    work, course = batch["lessons"][2:]

    assert question_for(work, "first_step")["correctAnswer"] == "Put one schedule and one pen in each folder"
    assert question_for(work, "next_step")["correctAnswer"] == "Check every folder has the same two items"
    assert question_for(work, "after_check")["correctAnswer"] == "Place the packs on the table by the front door"
    assert question_for(work, "finish_time")["correctAnswer"] == "By 14:00"
    assert question_for(course, "course_days")["correctAnswer"] == "Monday and Wednesday"
    assert question_for(course, "absence_action")["correctAnswer"] == "Read the class notes later"
    assert question_for(course, "absence_notice_deadline")["correctAnswer"] == "Before 12:00 on that day"
    assert question_for(course, "end_assessment")["correctAnswer"] == "There is no test"


def test_texts_and_options_avoid_personal_contact_details_and_external_assumptions():
    batch = load_batch()

    for lesson in batch["lessons"]:
        assert "@" not in lesson["readingText"]
        assert not re.search(r"\b\d{3}[- ]\d{3,}\b", lesson["readingText"])
        for question in lesson["questions"]:
            assert question["evidenceExcerpt"] in lesson["readingText"]
