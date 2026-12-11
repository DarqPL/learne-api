package com.learne.backend.teacher.content.service;

import com.learne.backend.teacher.content.entity.Course;
import com.learne.backend.teacher.content.entity.Lesson;
import com.learne.backend.teacher.content.entity.Question;
import com.learne.backend.teacher.content.entity.QuestionOption;
import com.learne.backend.teacher.content.enums.CefrLevel;
import com.learne.backend.teacher.content.enums.ContentStatus;
import com.learne.backend.teacher.content.enums.QuestionType;
import com.learne.backend.teacher.content.enums.SkillType;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Validates that approved content can be used as a placement assessment item.
 *
 * <p>Placement selection is driven by authoritative question metadata, not by course type or by
 * reusing the legacy {@code difficulty} string. A Listening item uses the owning approved lesson's
 * managed audio as its stimulus; no public URL is manufactured here.</p>
 */
public final class PlacementItemEligibility {
    public static final Set<SkillType> ASSESSED_SKILLS = EnumSet.of(
            SkillType.VOCABULARY, SkillType.GRAMMAR, SkillType.READING, SkillType.LISTENING);
    public static final Set<QuestionType> OBJECTIVE_QUESTION_TYPES = EnumSet.of(
            QuestionType.MULTIPLE_CHOICE, QuestionType.TRUE_FALSE, QuestionType.FILL_BLANK, QuestionType.WORD_ORDER);

    private static final Pattern MANAGED_AUDIO_PUBLIC_ID =
            Pattern.compile("learne/(course-audio|listening-audio)/[A-Za-z0-9_-]+");

    private PlacementItemEligibility() {
    }

    public enum Violation {
        MISSING_SKILL,
        MISSING_LESSON_SKILL,
        LESSON_SKILL_MISMATCH,
        UNSUPPORTED_SKILL,
        MISSING_LEVEL,
        MISSING_KNOWLEDGE_POINT,
        UNSUPPORTED_QUESTION_TYPE,
        INCOMPLETE_OBJECTIVE_GRADING,
        QUESTION_NOT_APPROVED,
        NOT_PLACEMENT_LESSON,
        LESSON_NOT_APPROVED,
        COURSE_NOT_APPROVED,
        MISSING_LISTENING_AUDIO,
        UNAPPROVED_LISTENING_MEDIA
    }

    public record PlacementItemMetadata(
            Question question,
            SkillType skill,
            CefrLevel level,
            String knowledgePoint,
            QuestionType questionType,
            String listeningAudioUrl,
            String listeningAudioPublicId) {
    }

    public static final class IneligibleException extends RuntimeException {
        private final Violation violation;

        private IneligibleException(Violation violation, String message) {
            super(message);
            this.violation = violation;
        }

        public Violation violation() {
            return violation;
        }
    }

    public static Optional<PlacementItemMetadata> findEligible(Question question) {
        try {
            return Optional.of(requireEligible(question));
        } catch (IneligibleException exception) {
            return Optional.empty();
        }
    }

    public static PlacementItemMetadata requireEligible(Question question) {
        if (question == null) {
            throw ineligible(question, Violation.MISSING_SKILL, "Placement question is missing.");
        }
        Lesson lesson = question.getLesson();
        SkillType skill = question.getSkillType();
        if (skill == null) {
            throw ineligible(question, Violation.MISSING_SKILL, "Question is missing authoritative skill metadata.");
        }
        SkillType lessonSkill = lesson == null ? null : lesson.getSkillType();
        if (lessonSkill == null) {
            throw ineligible(question, Violation.MISSING_LESSON_SKILL, "Owning lesson is missing its skill.");
        }
        if (skill != lessonSkill) {
            throw ineligible(question, Violation.LESSON_SKILL_MISMATCH,
                    "Question skill " + skill + " does not agree with lesson skill " + lessonSkill + ".");
        }
        if (!ASSESSED_SKILLS.contains(skill)) {
            throw ineligible(question, Violation.UNSUPPORTED_SKILL,
                    "Skill " + skill + " is not assessed by placement.");
        }
        if (question.getCefrLevel() == null) {
            throw ineligible(question, Violation.MISSING_LEVEL, "Question is missing a CEFR level.");
        }
        if (question.getKnowledgePoint() == null || question.getKnowledgePoint().isBlank()) {
            throw ineligible(question, Violation.MISSING_KNOWLEDGE_POINT, "Question is missing a knowledge point.");
        }
        if (!OBJECTIVE_QUESTION_TYPES.contains(question.getType())) {
            throw ineligible(question, Violation.UNSUPPORTED_QUESTION_TYPE,
                    "Question type " + question.getType() + " is not objectively gradable for placement.");
        }
        requireObjectiveGradingMaterial(question);

        if (question.getStatus() != ContentStatus.APPROVED) {
            throw ineligible(question, Violation.QUESTION_NOT_APPROVED, "Question is not approved.");
        }
        if (!lesson.isPlacementTest()) {
            throw ineligible(question, Violation.NOT_PLACEMENT_LESSON,
                    "Owning lesson is not an approved placement lesson.");
        }
        if (lesson.getStatus() != ContentStatus.APPROVED) {
            throw ineligible(question, Violation.LESSON_NOT_APPROVED, "Owning lesson is not approved.");
        }
        Course course = lesson.getTopic() == null ? null : lesson.getTopic().getCourse();
        if (course == null || course.getStatus() != ContentStatus.APPROVED) {
            throw ineligible(question, Violation.COURSE_NOT_APPROVED, "Owning course is not approved.");
        }

        String audioUrl = null;
        String audioPublicId = null;
        if (skill == SkillType.LISTENING) {
            audioUrl = lesson.getAudioUrl();
            audioPublicId = lesson.getAudioPublicId();
            if (audioUrl == null || audioUrl.isBlank() || audioPublicId == null || audioPublicId.isBlank()) {
                throw ineligible(question, Violation.MISSING_LISTENING_AUDIO,
                        "Listening placement item has no audio stimulus.");
            }
            if (!MANAGED_AUDIO_PUBLIC_ID.matcher(audioPublicId).matches()) {
                throw ineligible(question, Violation.UNAPPROVED_LISTENING_MEDIA,
                        "Listening placement item audio is not managed, authorized media.");
            }
        }

        return new PlacementItemMetadata(question, skill, question.getCefrLevel(),
                question.getKnowledgePoint().trim(), question.getType(), audioUrl, audioPublicId);
    }

    private static void requireObjectiveGradingMaterial(Question question) {
        if (question.getType() == QuestionType.MULTIPLE_CHOICE || question.getType() == QuestionType.TRUE_FALSE) {
            long activeOptions = question.getOptions().stream().filter(QuestionOption::isActive).count();
            long correctOptions = question.getOptions().stream()
                    .filter(QuestionOption::isActive)
                    .filter(QuestionOption::isCorrect)
                    .count();
            if (activeOptions < 2 || correctOptions != 1) {
                throw ineligible(question, Violation.INCOMPLETE_OBJECTIVE_GRADING,
                        "Choice question must have at least two active options and exactly one correct option.");
            }
            return;
        }
        if (question.getCorrectAnswer() == null || question.getCorrectAnswer().isBlank()) {
            throw ineligible(question, Violation.INCOMPLETE_OBJECTIVE_GRADING,
                    "Question is missing its deterministic correct answer.");
        }
    }

    private static IneligibleException ineligible(Question question, Violation violation, String message) {
        String questionId = question == null || question.getId() == null ? "unknown" : question.getId().toString();
        return new IneligibleException(violation, "Placement item " + questionId + ": " + message);
    }
}
