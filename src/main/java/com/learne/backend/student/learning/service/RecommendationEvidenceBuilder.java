package com.learne.backend.student.learning.service;

import com.learne.backend.domain.auth.User;
import com.learne.backend.shared.api.ApiException;
import com.learne.backend.student.learning.entity.CourseEnrollment;
import com.learne.backend.student.learning.entity.PlacementAttempt;
import com.learne.backend.student.learning.entity.PlacementAttemptAnswer;
import com.learne.backend.student.learning.entity.PlacementAttemptQuestion;
import com.learne.backend.student.learning.entity.QuestionAnswer;
import com.learne.backend.student.learning.entity.QuizAttempt;
import com.learne.backend.student.learning.enums.EnrollmentStatus;
import com.learne.backend.student.learning.enums.PlacementAttemptStatus;
import com.learne.backend.student.learning.enums.QuizAttemptStatus;
import com.learne.backend.student.learning.repository.CourseEnrollmentRepository;
import com.learne.backend.student.learning.repository.PlacementAttemptRepository;
import com.learne.backend.student.learning.repository.QuestionAnswerRepository;
import com.learne.backend.student.learning.repository.QuizAttemptRepository;
import com.learne.backend.teacher.content.entity.Lesson;
import com.learne.backend.teacher.content.entity.Question;
import com.learne.backend.teacher.content.enums.SkillType;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Builds the bounded, privacy-conscious evidence used to rank courses.
 *
 * <p>Placement evidence comes from immutable version 2 attempt snapshots through
 * {@link PlacementScoreProfileCalculator}. History evidence is limited to persisted answered rows of
 * submitted quiz attempts and is aggregated per supported skill. Nothing in this class loads raw
 * answer text, email addresses, or a stable student identifier into the evidence.</p>
 */
@Service
public class RecommendationEvidenceBuilder {
    static final int MAX_RECENT_HISTORY_ATTEMPTS = 20;
    static final int MAX_RECENT_HISTORY_ANSWERS = 200;
    static final int MAX_RECENT_COURSES = 5;
    static final int MAX_RECENT_LESSON_TITLES = 5;
    /**
     * Must match the AI service request-validator limit for every weak-knowledge-point list
     * ({@code MAX_HISTORY_ITEMS = 20}). The AI request contract is exact-shape and rejects an
     * over-limit list with a 400, which the backend would surface as service-unavailable, so every
     * list sent to the AI service is bounded here.
     */
    static final int MAX_WEAK_KNOWLEDGE_POINTS = 20;

    private static final Set<SkillType> SUPPORTED_SKILLS = Set.copyOf(PlacementScoreProfileCalculator.ASSESSED_SKILLS);

    private final PlacementAttemptRepository placementAttemptRepository;
    private final CourseEnrollmentRepository courseEnrollmentRepository;
    private final QuestionAnswerRepository questionAnswerRepository;
    private final QuizAttemptRepository quizAttemptRepository;

    public RecommendationEvidenceBuilder(
            PlacementAttemptRepository placementAttemptRepository,
            CourseEnrollmentRepository courseEnrollmentRepository,
            QuestionAnswerRepository questionAnswerRepository,
            QuizAttemptRepository quizAttemptRepository) {
        this.placementAttemptRepository = placementAttemptRepository;
        this.courseEnrollmentRepository = courseEnrollmentRepository;
        this.questionAnswerRepository = questionAnswerRepository;
        this.quizAttemptRepository = quizAttemptRepository;
    }

    /**
     * Resolves the single evidence source for this request. A submitted placement always wins. When
     * placement is absent, a completed enrollment or at least two distinct supported skills among
     * answered rows of submitted quiz attempts makes the student eligible.
     */
    public RecommendationEvidence build(User student, List<CourseEnrollment> enrollments) {
        PlacementAttempt placementAttempt = latestSubmittedPlacement(student);
        List<RecommendationEvidence.RecentCourseEvidence> recentCourses = recentCourses(enrollments);
        if (placementAttempt != null) {
            return placementEvidence(student, placementAttempt, recentCourses);
        }
        if (!hasEligibleLearningHistory(student)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Placement test or eligible learning history is required before generating course recommendations.");
        }
        return historyEvidence(student, recentCourses);
    }

    /**
     * Shared eligibility rule used by both recommendation generation and placement status. A student
     * without a submitted placement qualifies with a completed enrollment or answered rows from
     * submitted quiz attempts covering at least two distinct supported skills.
     */
    public boolean hasEligibleLearningHistory(User student) {
        if (courseEnrollmentRepository.existsByUserAndStatus(student, EnrollmentStatus.COMPLETED)) {
            return true;
        }
        List<SkillType> skills = questionAnswerRepository
                .findDistinctAnsweredSkillsByUserAndAttemptStatus(student, QuizAttemptStatus.SUBMITTED);
        long supportedSkills = skills == null ? 0 : skills.stream()
                .filter(skill -> skill != null && SUPPORTED_SKILLS.contains(skill))
                .distinct()
                .count();
        return supportedSkills >= 2;
    }

    private PlacementAttempt latestSubmittedPlacement(User student) {
        return placementAttemptRepository.findByUserAndStatus(student, PlacementAttemptStatus.SUBMITTED).stream()
                .max(Comparator.comparing(PlacementAttempt::getSubmittedAt, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(PlacementAttempt::getStartedAt, Comparator.nullsLast(Comparator.naturalOrder())))
                .orElse(null);
    }

    private RecommendationEvidence placementEvidence(User student, PlacementAttempt attempt,
                                                     List<RecommendationEvidence.RecentCourseEvidence> recentCourses) {
        PlacementScoreProfile profile = null;
        List<RecommendationEvidence.SkillAggregate> skillAggregates;
        if (attempt.getFormatVersion() == PlacementAttempt.FORMAT_VERSION_SKILL_LEVEL) {
            profile = placementProfile(attempt);
            skillAggregates = profile.skills().stream()
                    .map(skill -> new RecommendationEvidence.SkillAggregate(skill.skill(), skill.correctCount(),
                            skill.totalCount(),
                            skill.cells().stream().mapToInt(cell -> cell.answeredCount()).sum(),
                            boundedWeakKnowledgePoints(skill.weakKnowledgePoints())))
                    .toList();
        } else {
            skillAggregates = legacyPlacementSkillAggregates(attempt);
        }
        RecommendationEvidence.PlacementAttemptEvidence placement =
                new RecommendationEvidence.PlacementAttemptEvidence(
                        attempt.getId(),
                        attempt.getFormatVersion(),
                        attempt.getScorePercent(),
                        attempt.getSubmittedAt() == null ? null : attempt.getSubmittedAt().toString(),
                        profile);
        return new RecommendationEvidence(
                RecommendationEvidence.SOURCE_PLACEMENT,
                placement,
                skillAggregates,
                recentCourses,
                recentLessonTitles(recentHistoryAttempts(student)),
                weakKnowledgePoints(skillAggregates));
    }

    private PlacementScoreProfile placementProfile(PlacementAttempt attempt) {
        List<PlacementAttemptQuestion> questions = attempt.getQuestions();
        List<PlacementAttemptAnswer> answers = attempt.getAnswers();
        // Version 2 submit persists one answer row per snapshot item, including unanswered items. The
        // calculator correlates answers through the source question id, so a missing row or a broken
        // source attribution could otherwise be read as a wrong answer. Fail loudly instead of grading
        // an unverifiable cell as zero.
        Set<Long> answerQuestionIds = answers.stream()
                .map(PlacementAttemptAnswer::getQuestion)
                .filter(question -> question != null && question.getId() != null)
                .map(Question::getId)
                .collect(Collectors.toSet());
        boolean complete = answers.size() >= questions.size() && questions.stream()
                .allMatch(question -> question.getQuestion() != null
                        && question.getQuestion().getId() != null
                        && answerQuestionIds.contains(question.getQuestion().getId()));
        if (!complete) {
            throw new IllegalStateException("Placement attempt " + attempt.getId()
                    + " has incomplete answer correlation: " + answers.size() + " answers for "
                    + questions.size() + " items.");
        }
        return PlacementScoreProfileCalculator.calculate(questions, answers);
    }

    private List<String> boundedWeakKnowledgePoints(List<String> points) {
        if (points == null || points.isEmpty()) {
            return List.of();
        }
        return points.stream()
                .filter(point -> point != null && !point.isBlank())
                .distinct()
                .limit(MAX_WEAK_KNOWLEDGE_POINTS)
                .toList();
    }

    private List<String> weakKnowledgePoints(List<RecommendationEvidence.SkillAggregate> aggregates) {
        return aggregates.stream()
                .flatMap(aggregate -> aggregate.weakKnowledgePoints().stream())
                .distinct()
                .limit(MAX_WEAK_KNOWLEDGE_POINTS)
                .toList();
    }

    private List<RecommendationEvidence.SkillAggregate> legacyPlacementSkillAggregates(PlacementAttempt attempt) {
        Map<Long, PlacementAttemptAnswer> answersByQuestionId = attempt.getAnswers().stream()
                .filter(answer -> answer.getQuestion() != null && answer.getQuestion().getId() != null)
                .collect(Collectors.toMap(answer -> answer.getQuestion().getId(), answer -> answer,
                        (first, ignored) -> first));
        Map<String, HistoryAccumulator> bySkill = new LinkedHashMap<>();
        for (PlacementAttemptQuestion attemptQuestion : attempt.getQuestions()) {
            SkillType skill = supportedSkill(attemptQuestion.getSkill());
            if (skill == null) {
                // Legacy attempts had a Writing quota. Writing is NOT_ASSESSED in this feature, so a
                // legacy WRITING row must not become a measured strength, weakness, or knowledge point.
                continue;
            }
            PlacementAttemptAnswer answer = attemptQuestion.getQuestion() == null
                    ? null
                    : answersByQuestionId.get(attemptQuestion.getQuestion().getId());
            if (!isAnswered(answer)) {
                continue;
            }
            HistoryAccumulator accumulator =
                    bySkill.computeIfAbsent(skill.name(), ignored -> new HistoryAccumulator());
            accumulator.totalCount++;
            if (answer.isCorrect()) {
                accumulator.correctCount++;
            } else {
                // Version 1 attempts have no snapshot knowledge point; the live question is the only
                // attribution available. Version 2 uses the immutable snapshot path above.
                String knowledgePoint = attemptQuestion.getKnowledgePoint();
                if ((knowledgePoint == null || knowledgePoint.isBlank()) && attemptQuestion.getQuestion() != null) {
                    knowledgePoint = attemptQuestion.getQuestion().getKnowledgePoint();
                }
                if (knowledgePoint != null && !knowledgePoint.isBlank()) {
                    accumulator.weakKnowledgePoints.add(knowledgePoint.trim());
                }
            }
        }
        return bySkill.entrySet().stream()
                .map(entry -> new RecommendationEvidence.SkillAggregate(
                        entry.getKey(),
                        entry.getValue().correctCount,
                        entry.getValue().totalCount,
                        entry.getValue().totalCount,
                        boundedWeakKnowledgePoints(List.copyOf(entry.getValue().weakKnowledgePoints))))
                .toList();
    }

    private RecommendationEvidence historyEvidence(User student, List<RecommendationEvidence.RecentCourseEvidence> recentCourses) {
        List<QuizAttempt> recentAttempts = recentHistoryAttempts(student);
        List<QuestionAnswer> answers = recentAnswers(recentAttempts);
        Map<String, HistoryAccumulator> bySkill = new LinkedHashMap<>();
        Set<String> weaknesses = new LinkedHashSet<>();
        for (QuestionAnswer answer : answers) {
            if (!isAnswered(answer)) {
                continue;
            }
            SkillType skill = effectiveSkill(answer.getQuestion());
            if (skill == null || !SUPPORTED_SKILLS.contains(skill)) {
                continue;
            }
            HistoryAccumulator accumulator = bySkill.computeIfAbsent(skill.name(), ignored -> new HistoryAccumulator());
            accumulator.totalCount++;
            if (answer.isCorrect()) {
                accumulator.correctCount++;
            } else {
                Question question = answer.getQuestion();
                String knowledgePoint = question == null ? null : question.getKnowledgePoint();
                if (knowledgePoint != null && !knowledgePoint.isBlank()) {
                    String trimmed = knowledgePoint.trim();
                    accumulator.weakKnowledgePoints.add(trimmed);
                    if (weaknesses.size() < MAX_WEAK_KNOWLEDGE_POINTS) {
                        weaknesses.add(trimmed);
                    }
                }
            }
        }
        List<RecommendationEvidence.SkillAggregate> skillEvidence = bySkill.entrySet().stream()
                .map(entry -> new RecommendationEvidence.SkillAggregate(
                        entry.getKey(),
                        entry.getValue().correctCount,
                        entry.getValue().totalCount,
                        entry.getValue().totalCount,
                        boundedWeakKnowledgePoints(List.copyOf(entry.getValue().weakKnowledgePoints))))
                .toList();
        return new RecommendationEvidence(
                RecommendationEvidence.SOURCE_LEARNING_HISTORY,
                null,
                skillEvidence,
                recentCourses,
                recentLessonTitles(recentAttempts),
                List.copyOf(weaknesses));
    }

    private List<QuizAttempt> recentHistoryAttempts(User student) {
        if (student == null) {
            return List.of();
        }
        return quizAttemptRepository.findRecentByUserAndStatus(
                student, QuizAttemptStatus.SUBMITTED, PageRequest.of(0, MAX_RECENT_HISTORY_ATTEMPTS));
    }

    private List<QuestionAnswer> recentAnswers(List<QuizAttempt> recentAttempts) {
        List<Long> attemptIds = recentAttempts.stream()
                .map(QuizAttempt::getId)
                .filter(id -> id != null)
                .toList();
        if (attemptIds.isEmpty()) {
            return List.of();
        }
        return questionAnswerRepository.findRecentSubmittedByAttemptIdsWithQuestion(attemptIds).stream()
                .limit(MAX_RECENT_HISTORY_ANSWERS)
                .toList();
    }

    private List<String> recentLessonTitles(List<QuizAttempt> recentAttempts) {
        if (recentAttempts == null) {
            return List.of();
        }
        return recentAttempts.stream()
                .map(QuizAttempt::getLesson)
                .filter(lesson -> lesson != null && lesson.getTitle() != null && !lesson.getTitle().isBlank())
                .map(Lesson::getTitle)
                .distinct()
                .limit(MAX_RECENT_LESSON_TITLES)
                .toList();
    }

    private List<RecommendationEvidence.RecentCourseEvidence> recentCourses(List<CourseEnrollment> enrollments) {
        if (enrollments == null) {
            return List.of();
        }
        Map<Long, RecommendationEvidence.RecentCourseEvidence> courses = new LinkedHashMap<>();
        for (CourseEnrollment enrollment : enrollments) {
            if (enrollment == null || enrollment.getCourse() == null || enrollment.getCourse().getId() == null) {
                continue;
            }
            courses.computeIfAbsent(enrollment.getCourse().getId(), ignored -> new RecommendationEvidence.RecentCourseEvidence(
                    enrollment.getCourse().getId(),
                    enrollment.getCourse().getName(),
                    enrollment.getCourse().getLevel()));
            if (courses.size() >= MAX_RECENT_COURSES) {
                break;
            }
        }
        return new ArrayList<>(courses.values());
    }

    private SkillType effectiveSkill(Question question) {
        if (question == null) {
            return null;
        }
        if (question.getSkillType() != null) {
            return question.getSkillType();
        }
        return question.getLesson() == null ? null : question.getLesson().getSkillType();
    }

    private SkillType supportedSkill(String skill) {
        if (skill == null || skill.isBlank()) {
            return null;
        }
        try {
            SkillType parsed = SkillType.valueOf(skill);
            return SUPPORTED_SKILLS.contains(parsed) ? parsed : null;
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    /**
     * An unanswered row is graded incorrect by the existing submit flows, but it is not evidence of a
     * weakness. The answer marker is the persisted selection or text, not correctness.
     */
    private boolean isAnswered(PlacementAttemptAnswer answer) {
        return answer != null
                && (answer.getSelectedOption() != null
                || (answer.getSelectedOptionIdsJson() != null && !answer.getSelectedOptionIdsJson().isBlank())
                || (answer.getAnswerText() != null && !answer.getAnswerText().isBlank()));
    }

    private boolean isAnswered(QuestionAnswer answer) {
        return answer != null
                && (answer.getSelectedOption() != null
                || (answer.getSelectedOptionIdsJson() != null && !answer.getSelectedOptionIdsJson().isBlank())
                || (answer.getAnswerText() != null && !answer.getAnswerText().isBlank()));
    }

    private static final class HistoryAccumulator {
        private int correctCount;
        private int totalCount;
        private final Set<String> weakKnowledgePoints = new LinkedHashSet<>();
    }
}
