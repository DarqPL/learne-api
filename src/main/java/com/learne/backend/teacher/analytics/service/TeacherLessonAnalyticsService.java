package com.learne.backend.teacher.analytics.service;

import com.learne.backend.domain.auth.User;
import com.learne.backend.shared.api.ApiException;
import com.learne.backend.student.learning.entity.QuestionAnswer;
import com.learne.backend.student.learning.entity.QuizAttempt;
import com.learne.backend.student.learning.repository.QuestionAnswerRepository;
import com.learne.backend.student.learning.repository.QuizAttemptRepository;
import com.learne.backend.teacher.analytics.dto.TeacherLessonAttemptsPageResponse;
import com.learne.backend.teacher.analytics.dto.TeacherQuizAnswerDetailResponse;
import com.learne.backend.teacher.analytics.dto.TeacherQuizAttemptDetailResponse;
import com.learne.backend.teacher.analytics.dto.TeacherQuizAttemptSummaryResponse;
import com.learne.backend.teacher.analytics.dto.TeacherStudentAttemptSummaryResponse;
import com.learne.backend.teacher.analytics.repository.TeacherLessonAnalyticsRepository;
import com.learne.backend.teacher.analytics.repository.TeacherLessonAnalyticsRepository.AttemptFilter;
import com.learne.backend.teacher.analytics.repository.TeacherLessonAnalyticsRepository.AttemptRow;
import com.learne.backend.teacher.analytics.repository.TeacherLessonAnalyticsRepository.Counts;
import com.learne.backend.teacher.analytics.repository.TeacherLessonAnalyticsRepository.StudentPageRow;
import com.learne.backend.teacher.content.entity.Course;
import com.learne.backend.teacher.content.entity.CourseRevision;
import com.learne.backend.teacher.content.entity.Lesson;
import com.learne.backend.teacher.content.entity.LessonRevision;
import com.learne.backend.teacher.content.entity.Question;
import com.learne.backend.teacher.content.entity.QuestionOption;
import com.learne.backend.teacher.content.entity.TopicRevision;
import com.learne.backend.teacher.content.enums.QuestionType;
import com.learne.backend.teacher.content.repository.CourseRepository;
import com.learne.backend.teacher.content.repository.CourseRevisionRepository;
import com.learne.backend.teacher.content.repository.LessonRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TeacherLessonAnalyticsService {
    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_QUERY_LENGTH = 100;

    private final CourseRepository courseRepository;
    private final CourseRevisionRepository courseRevisionRepository;
    private final LessonRepository lessonRepository;
    private final TeacherLessonAnalyticsRepository analyticsRepository;
    private final QuizAttemptRepository quizAttemptRepository;
    private final QuestionAnswerRepository questionAnswerRepository;

    public TeacherLessonAnalyticsService(CourseRepository courseRepository,
                                         CourseRevisionRepository courseRevisionRepository,
                                         LessonRepository lessonRepository,
                                         TeacherLessonAnalyticsRepository analyticsRepository,
                                         QuizAttemptRepository quizAttemptRepository,
                                         QuestionAnswerRepository questionAnswerRepository) {
        this.courseRepository = courseRepository;
        this.courseRevisionRepository = courseRevisionRepository;
        this.lessonRepository = lessonRepository;
        this.analyticsRepository = analyticsRepository;
        this.quizAttemptRepository = quizAttemptRepository;
        this.questionAnswerRepository = questionAnswerRepository;
    }

    @Transactional(readOnly = true)
    public TeacherLessonAttemptsPageResponse listAttempts(User teacher, Long courseId, Long lessonId,
                                                          Long revisionId, String q, LocalDate from,
                                                          LocalDate to, String result, Integer page,
                                                          Integer size) {
        if (courseRepository.findByIdAndTeacher(courseId, teacher).isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Course not found.");
        }
        Long liveLessonId = resolveLessonId(teacher, courseId, lessonId, revisionId);
        int normalizedPage = page == null ? 0 : Math.max(0, page);
        int normalizedSize = size == null ? DEFAULT_PAGE_SIZE : Math.max(1, Math.min(size, MAX_PAGE_SIZE));
        Boolean passed = parsePassed(result);
        if (from != null && to != null && from.isAfter(to)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid date range.");
        }
        Instant fromInclusive = from == null ? null : from.atStartOfDay(VIETNAM_ZONE).toInstant();
        Instant toExclusive = to == null ? null : to.plusDays(1).atStartOfDay(VIETNAM_ZONE).toInstant();
        if (liveLessonId == null) {
            return new TeacherLessonAttemptsPageResponse(null, 0L, normalizedPage, normalizedSize, 0L, 0, List.of());
        }

        AttemptFilter filter = new AttemptFilter(
                liveLessonId, normalizeQuery(q), fromInclusive, toExclusive, passed);
        Counts counts = analyticsRepository.count(filter);
        long totalElements = counts.studentCount();
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil(totalElements / (double) normalizedSize);
        List<StudentPageRow> pageRows = totalElements == 0
                ? List.of()
                : analyticsRepository.findStudentPage(filter, normalizedSize, offset(normalizedPage, normalizedSize));
        List<TeacherStudentAttemptSummaryResponse> content = buildSummaries(filter, pageRows);
        return new TeacherLessonAttemptsPageResponse(
                liveLessonId,
                counts.attemptCount(),
                normalizedPage,
                normalizedSize,
                totalElements,
                totalPages,
                content);
    }

    @Transactional(readOnly = true)
    public TeacherQuizAttemptDetailResponse getAttemptDetail(User teacher, Long attemptId) {
        QuizAttempt attempt = quizAttemptRepository.findById(attemptId)
                .orElseThrow(TeacherLessonAnalyticsService::attemptNotFound);
        Lesson lesson = attempt.getLesson();
        if (lesson == null || lesson.isPlacementTest() || !belongsToTeacher(lesson, teacher)) {
            throw attemptNotFound();
        }
        List<QuestionAnswer> answers = questionAnswerRepository
                .findByQuizAttemptOrderByQuestionOrderIndexAscQuestionIdAsc(attempt);
        User student = attempt.getUser();
        int attemptNumber = analyticsRepository.findAttemptNumber(attempt.getId());
        return new TeacherQuizAttemptDetailResponse(
                attempt.getId(),
                lesson.getId(),
                student.getId(),
                student.getFullName(),
                student.getEmail(),
                attemptNumber,
                attempt.getSubmittedAt(),
                attempt.getDurationSeconds(),
                attempt.getScorePercent(),
                attempt.isPassed(),
                attempt.getEarnedXp(),
                answers.stream().map(TeacherLessonAnalyticsService::toAnswerDetail).toList());
    }

    private static boolean belongsToTeacher(Lesson lesson, User teacher) {
        if (lesson.getTopic() == null || lesson.getTopic().getCourse() == null) {
            return false;
        }
        Course course = lesson.getTopic().getCourse();
        return course.getTeacher() != null
                && Objects.equals(course.getTeacher().getId(), teacher.getId());
    }

    private static TeacherQuizAnswerDetailResponse toAnswerDetail(QuestionAnswer answer) {
        Question question = answer.getQuestion();
        QuestionOption selectedOption = answer.getSelectedOption();
        boolean optionGrading = usesOptionGrading(question);
        return new TeacherQuizAnswerDetailResponse(
                question.getId(),
                question.getType().name(),
                question.getQuestionText(),
                answer.getAnswerText(),
                selectedOption == null ? null : selectedOption.getId(),
                selectedOption == null ? null : selectedOption.getOptionText(),
                answer.isCorrect(),
                answer.getScorePercent(),
                answer.getEarnedXp(),
                answer.getFeedback(),
                optionGrading ? null : question.getCorrectAnswer(),
                optionGrading ? correctOptionId(question) : null,
                optionGrading ? correctOptionText(question) : null,
                question.getExplanation());
    }

    private static boolean usesOptionGrading(Question question) {
        return question.getType() == QuestionType.MULTIPLE_CHOICE
                || (question.getType() == QuestionType.TRUE_FALSE
                        && question.getOptions().stream().anyMatch(QuestionOption::isActive));
    }

    private static Long correctOptionId(Question question) {
        return question.getOptions().stream()
                .filter(QuestionOption::isActive)
                .filter(QuestionOption::isCorrect)
                .findFirst()
                .map(QuestionOption::getId)
                .orElse(null);
    }

    private static String correctOptionText(Question question) {
        return question.getOptions().stream()
                .filter(QuestionOption::isActive)
                .filter(QuestionOption::isCorrect)
                .findFirst()
                .map(QuestionOption::getOptionText)
                .orElse(null);
    }

    private Long resolveLessonId(User teacher, Long courseId, Long lessonId, Long revisionId) {
        if (revisionId == null) {
            Lesson lesson = lessonRepository.findByIdWithTopicAndCourse(lessonId)
                    .orElseThrow(TeacherLessonAnalyticsService::lessonNotFound);
            if (lesson.isPlacementTest() || !belongsToCourseTeacher(lesson, courseId, teacher)) {
                throw lessonNotFound();
            }
            return lesson.getId();
        }

        CourseRevision revision = courseRevisionRepository.findById(revisionId)
                .orElseThrow(TeacherLessonAnalyticsService::lessonNotFound);
        if (revision.getCourse() == null
                || !Objects.equals(revision.getCourse().getId(), courseId)
                || revision.getTeacher() == null
                || !Objects.equals(revision.getTeacher().getId(), teacher.getId())) {
            throw lessonNotFound();
        }
        LessonRevision lessonRevision = findLessonRevision(revision, lessonId);
        if (lessonRevision == null
                || lessonRevision.getTeacher() == null
                || !Objects.equals(lessonRevision.getTeacher().getId(), teacher.getId())) {
            throw lessonNotFound();
        }
        if (lessonRevision.isPlacementTest()) {
            throw lessonNotFound();
        }
        if (lessonRevision.getSourceLesson() == null) {
            return null;
        }
        long sourceLessonId = lessonRevision.getSourceLesson().getId();
        Lesson sourceLesson = lessonRepository.findByIdWithTopicAndCourse(sourceLessonId)
                .orElseThrow(TeacherLessonAnalyticsService::lessonNotFound);
        if (!belongsToCourseTeacher(sourceLesson, courseId, teacher)) {
            throw lessonNotFound();
        }
        return sourceLesson.getId();
    }

    private static LessonRevision findLessonRevision(CourseRevision revision, Long lessonId) {
        for (TopicRevision topic : revision.getTopics()) {
            for (LessonRevision lessonRevision : topic.getLessons()) {
                if (Objects.equals(lessonRevision.getId(), lessonId)) {
                    return lessonRevision;
                }
            }
        }
        return null;
    }

    private static boolean belongsToCourseTeacher(Lesson lesson, Long courseId, User teacher) {
        if (lesson.getTopic() == null || lesson.getTopic().getCourse() == null) {
            return false;
        }
        Course course = lesson.getTopic().getCourse();
        return Objects.equals(course.getId(), courseId)
                && course.getTeacher() != null
                && Objects.equals(course.getTeacher().getId(), teacher.getId());
    }

    private List<TeacherStudentAttemptSummaryResponse> buildSummaries(AttemptFilter filter,
                                                                      List<StudentPageRow> pageRows) {
        if (pageRows.isEmpty()) {
            return List.of();
        }
        List<Long> studentIds = pageRows.stream().map(StudentPageRow::studentId).toList();
        List<AttemptRow> attemptRows = analyticsRepository.findAttemptsForStudents(filter, studentIds);
        Map<Long, List<AttemptRow>> attemptsByStudent = new LinkedHashMap<>();
        for (AttemptRow attempt : attemptRows) {
            attemptsByStudent.computeIfAbsent(attempt.studentId(), key -> new ArrayList<>()).add(attempt);
        }

        List<TeacherStudentAttemptSummaryResponse> content = new ArrayList<>(pageRows.size());
        for (StudentPageRow student : pageRows) {
            List<AttemptRow> attemptsForStudent = attemptsByStudent.get(student.studentId());
            if (attemptsForStudent == null || attemptsForStudent.isEmpty()) {
                continue;
            }
            List<TeacherQuizAttemptSummaryResponse> attempts = attemptsForStudent.stream()
                    .map(TeacherLessonAnalyticsService::toAttemptResponse)
                    .toList();
            AttemptRow latest = attemptsForStudent.getFirst();
            int bestScorePercent = attemptsForStudent.stream()
                    .mapToInt(AttemptRow::scorePercent)
                    .max()
                    .orElse(0);
            content.add(new TeacherStudentAttemptSummaryResponse(
                    student.studentId(),
                    student.fullName(),
                    student.email(),
                    attempts.size(),
                    bestScorePercent,
                    latest.scorePercent(),
                    latest.passed(),
                    latest.submittedAt(),
                    attempts));
        }
        return content;
    }

    private static TeacherQuizAttemptSummaryResponse toAttemptResponse(AttemptRow row) {
        return new TeacherQuizAttemptSummaryResponse(
                row.attemptId(),
                row.attemptNumber(),
                row.submittedAt(),
                row.durationSeconds(),
                row.scorePercent(),
                row.passed(),
                row.earnedXp());
    }

    private static Boolean parsePassed(String result) {
        if (result == null) {
            return null;
        }
        String normalized = result.trim();
        if (normalized.isEmpty()) {
            return null;
        }
        return switch (normalized.toUpperCase(Locale.ROOT)) {
            case "ALL" -> null;
            case "PASSED" -> true;
            case "FAILED" -> false;
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid result filter.");
        };
    }

    private static String normalizeQuery(String query) {
        if (query == null) {
            return null;
        }
        String normalized = query.trim();
        if (normalized.isEmpty()) {
            return null;
        }
        if (normalized.length() > MAX_QUERY_LENGTH) {
            normalized = normalized.substring(0, MAX_QUERY_LENGTH);
        }
        return normalized.toLowerCase(Locale.ROOT)
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
    }

    private static int offset(int page, int size) {
        return (int) Math.min(Integer.MAX_VALUE, (long) page * size);
    }

    private static ApiException lessonNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "Lesson not found.");
    }

    private static ApiException attemptNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "Quiz attempt not found.");
    }
}
