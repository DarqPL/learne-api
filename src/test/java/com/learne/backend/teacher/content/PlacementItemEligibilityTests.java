package com.learne.backend.teacher.content;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.learne.backend.teacher.content.entity.Course;
import com.learne.backend.teacher.content.entity.Lesson;
import com.learne.backend.teacher.content.entity.Question;
import com.learne.backend.teacher.content.entity.QuestionOption;
import com.learne.backend.teacher.content.entity.Topic;
import com.learne.backend.teacher.content.enums.CefrLevel;
import com.learne.backend.teacher.content.enums.ContentStatus;
import com.learne.backend.teacher.content.enums.CourseType;
import com.learne.backend.teacher.content.enums.QuestionType;
import com.learne.backend.teacher.content.enums.SkillType;
import com.learne.backend.teacher.content.service.PlacementItemEligibility;
import com.learne.backend.teacher.content.service.PlacementItemEligibility.IneligibleException;
import com.learne.backend.teacher.content.service.PlacementItemEligibility.Violation;
import org.junit.jupiter.api.Test;

class PlacementItemEligibilityTests {

    @Test
    void acceptsObjectiveQuestionWithAuthoritativeSkillLevelAndKnowledgePoint() {
        Question question = placementQuestion(SkillType.GRAMMAR);

        PlacementItemEligibility.PlacementItemMetadata metadata = PlacementItemEligibility.requireEligible(question);

        assertThat(metadata.skill()).isEqualTo(SkillType.GRAMMAR);
        assertThat(metadata.level()).isEqualTo(CefrLevel.A2);
        assertThat(metadata.knowledgePoint()).isEqualTo("present simple");
        assertThat(metadata.questionType()).isEqualTo(QuestionType.MULTIPLE_CHOICE);
        assertThat(metadata.listeningAudioUrl()).isNull();
        assertThat(metadata.listeningAudioPublicId()).isNull();
    }

    @Test
    void rejectsQuestionWithoutSkillMetadata() {
        Question question = placementQuestion(SkillType.GRAMMAR);
        question.setSkillType(null);

        assertViolation(question, Violation.MISSING_SKILL);
    }

    @Test
    void rejectsQuestionWithoutCefrLevel() {
        Question question = placementQuestion(SkillType.GRAMMAR);
        question.setCefrLevel(null);

        assertViolation(question, Violation.MISSING_LEVEL);
    }

    @Test
    void rejectsQuestionWithoutKnowledgePoint() {
        Question question = placementQuestion(SkillType.GRAMMAR);
        question.setKnowledgePoint("  ");

        assertViolation(question, Violation.MISSING_KNOWLEDGE_POINT);
    }

    @Test
    void rejectsQuestionWhoseSkillDoesNotAgreeWithOwningLesson() {
        Question question = placementQuestion(SkillType.GRAMMAR);
        question.setSkillType(SkillType.VOCABULARY);

        assertViolation(question, Violation.LESSON_SKILL_MISMATCH);
    }

    @Test
    void rejectsUnsupportedFreeResponseQuestionType() {
        Question question = placementQuestion(SkillType.GRAMMAR);
        question.setType(QuestionType.SHORT_ANSWER);

        assertViolation(question, Violation.UNSUPPORTED_QUESTION_TYPE);
    }

    @Test
    void rejectsWritingItemsBecauseWritingIsNotAssessed() {
        Question question = placementQuestion(SkillType.WRITING);

        assertViolation(question, Violation.UNSUPPORTED_SKILL);
    }

    @Test
    void rejectsListeningItemWithoutAudioStimulus() {
        Question question = placementQuestion(SkillType.LISTENING);

        assertViolation(question, Violation.MISSING_LISTENING_AUDIO);
    }

    @Test
    void rejectsListeningItemWhoseAudioIsNotManagedMedia() {
        Question question = placementQuestion(SkillType.LISTENING);
        question.getLesson().setAudioUrl("https://example.com/public/clip.mp3");
        question.getLesson().setAudioPublicId("external/clip");

        assertViolation(question, Violation.UNAPPROVED_LISTENING_MEDIA);
    }

    @Test
    void acceptsListeningItemWithApprovedManagedAudioStimulus() {
        Question question = placementQuestion(SkillType.LISTENING);
        question.getLesson().setAudioUrl("https://res.cloudinary.com/demo/video/upload/learne/listening-audio/clip.mp3");
        question.getLesson().setAudioPublicId("learne/listening-audio/clip");

        PlacementItemEligibility.PlacementItemMetadata metadata = PlacementItemEligibility.requireEligible(question);

        assertThat(metadata.skill()).isEqualTo(SkillType.LISTENING);
        assertThat(metadata.listeningAudioUrl()).contains("learne/listening-audio/clip.mp3");
        assertThat(metadata.listeningAudioPublicId()).isEqualTo("learne/listening-audio/clip");
    }

    @Test
    void acceptsUploadedCourseAudioStimulus() {
        Question question = placementQuestion(SkillType.LISTENING);
        question.getLesson().setAudioUrl("https://res.cloudinary.com/demo/video/upload/learne/course-audio/upload-1.mp3");
        question.getLesson().setAudioPublicId("learne/course-audio/upload-1");

        assertThat(PlacementItemEligibility.requireEligible(question).listeningAudioPublicId())
                .isEqualTo("learne/course-audio/upload-1");
    }

    @Test
    void rejectsUnapprovedPlacementQuestion() {
        Question question = placementQuestion(SkillType.GRAMMAR);
        question.setStatus(ContentStatus.DRAFT);

        assertViolation(question, Violation.QUESTION_NOT_APPROVED);
    }

    private void assertViolation(Question question, Violation expected) {
        assertThatThrownBy(() -> PlacementItemEligibility.requireEligible(question))
                .isInstanceOf(IneligibleException.class)
                .satisfies(exception -> assertThat(((IneligibleException) exception).violation())
                        .isEqualTo(expected));
    }

    private Question placementQuestion(SkillType skill) {
        Course course = new Course();
        course.setName("Placement " + skill);
        course.setType(CourseType.COMPREHENSIVE);
        course.setLevel("A1");
        course.setStatus(ContentStatus.APPROVED);

        Topic topic = new Topic();
        topic.setCourse(course);
        topic.setName("Topic");
        topic.setOrderIndex(1);

        Lesson lesson = new Lesson();
        lesson.setTopic(topic);
        lesson.setTitle("Placement lesson");
        lesson.setContent("Placement content");
        lesson.setSkillType(skill);
        lesson.setOrderIndex(1);
        lesson.setXpReward(0);
        lesson.setPlacementTest(true);
        lesson.setStatus(ContentStatus.APPROVED);

        Question question = new Question();
        question.setLesson(lesson);
        question.setType(QuestionType.MULTIPLE_CHOICE);
        question.setQuestionText("Choose the correct answer.");
        question.setCorrectAnswer("A");
        question.setKnowledgePoint("present simple");
        question.setOrderIndex(1);
        question.setDifficulty("EASY");
        question.setXpReward(5);
        question.setStatus(ContentStatus.APPROVED);
        question.setSkillType(skill);
        question.setCefrLevel(CefrLevel.A2);
        question.getOptions().add(option(question, "A", true));
        question.getOptions().add(option(question, "B", false));
        return question;
    }

    private QuestionOption option(Question question, String text, boolean correct) {
        QuestionOption option = new QuestionOption();
        option.setQuestion(question);
        option.setOptionText(text);
        option.setCorrect(correct);
        option.setOrderIndex(1);
        return option;
    }
}
