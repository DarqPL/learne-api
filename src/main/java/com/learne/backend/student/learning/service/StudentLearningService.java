package com.learne.backend.student.learning.service;

import com.learne.backend.cache.CacheInvalidationService;
import com.learne.backend.domain.auth.User;
import com.learne.backend.monetization.service.CourseAccessService;
import com.learne.backend.shared.dashboard.service.LeaderboardReadCacheService;
import com.learne.backend.shared.api.ApiException;
import com.learne.backend.shared.pagination.CursorPageResponse;
import com.learne.backend.shared.pagination.CursorTokenService;
import com.learne.backend.student.learning.dto.QuizAttemptSessionResponse;
import com.learne.backend.student.learning.dto.SharedStudentCourseDetailResponse;
import com.learne.backend.student.learning.dto.StartStudentQuizResponse;
import com.learne.backend.student.learning.dto.SubmitQuizRequest;
import com.learne.backend.student.learning.dto.SubmitQuizResponse;
import com.learne.backend.student.learning.dto.StudentActiveCourseResponse;
import com.learne.backend.student.learning.dto.StudentCourseDetailResponse;
import com.learne.backend.student.learning.dto.StudentCourseSummaryResponse;
import com.learne.backend.student.learning.dto.StudentDashboardResponse;
import com.learne.backend.student.learning.dto.StudentEnrollmentProgressResponse;
import com.learne.backend.student.learning.dto.StudentEnrollmentResponse;
import com.learne.backend.student.learning.dto.StudentEnrollmentSummaryResponse;
import com.learne.backend.student.learning.dto.StudentQuizAnswerResultResponse;
import com.learne.backend.student.learning.dto.StudentQuizAttemptResponse;
import com.learne.backend.student.learning.dto.StudentQuizProgressResponse;
import com.learne.backend.student.learning.dto.StudentQuizQuestionResponse;
import com.learne.backend.student.learning.dto.StudentQuizResponse;
import com.learne.backend.student.learning.dto.StudentRecentActivityResponse;
import com.learne.backend.student.learning.dto.StudentStatsResponse;
import com.learne.backend.student.learning.entity.CourseEnrollment;
import com.learne.backend.student.learning.entity.LessonProgress;
import com.learne.backend.student.learning.entity.QuestionAnswer;
import com.learne.backend.student.learning.entity.QuizAttempt;
import com.learne.backend.student.learning.entity.QuizAttemptSession;
import com.learne.backend.student.learning.enums.EnrollmentStatus;
import com.learne.backend.student.learning.enums.CourseAccessStatus;
import com.learne.backend.student.learning.enums.LessonProgressStatus;
import com.learne.backend.student.learning.enums.QuizAttemptStatus;
import com.learne.backend.student.learning.repository.CourseEnrollmentRepository;
import com.learne.backend.student.learning.repository.CourseCatalogRow;
import com.learne.backend.student.learning.repository.LearningActivityRepository;
import com.learne.backend.student.learning.repository.LessonProgressRepository;
import com.learne.backend.student.learning.repository.QuestionAnswerRepository;
import com.learne.backend.student.learning.repository.QuizAttemptRepository;
import com.learne.backend.student.learning.repository.QuizAttemptSessionRepository;
import com.learne.backend.teacher.content.entity.Course;
import com.learne.backend.teacher.content.entity.Lesson;
import com.learne.backend.teacher.content.entity.Question;
import com.learne.backend.teacher.content.entity.QuestionOption;
import com.learne.backend.teacher.content.entity.Topic;
import com.learne.backend.teacher.content.enums.ContentStatus;
import com.learne.backend.teacher.content.enums.QuestionType;
import com.learne.backend.teacher.content.repository.CourseRepository;
import com.learne.backend.teacher.content.repository.QuestionRepository;
import jakarta.persistence.EntityManager;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.Map;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class StudentLearningService {
    private static final Instant FIRST_PAGE_DESC_CURSOR_INSTANT = Instant.parse("9999-12-31T23:59:59Z");
    private static final Long FIRST_PAGE_DESC_CURSOR_ID = Long.MAX_VALUE;
    private static final Duration SESSION_TTL = Duration.ofHours(2);
    private static final Duration SESSION_GRACE = Duration.ofHours(24);

    private final CourseRepository courseRepository;
    private final CourseEnrollmentRepository courseEnrollmentRepository;
    private final LessonProgressRepository lessonProgressRepository;
    private final QuestionRepository questionRepository;
    private final QuizAttemptRepository quizAttemptRepository;
    private final QuizAttemptSessionRepository quizAttemptSessionRepository;
    private final QuestionAnswerRepository questionAnswerRepository;
    private final LearningActivityRepository learningActivityRepository;
    private final StudentQuizGradingService studentQuizGradingService;
    private final StudentStatsService studentStatsService;
    private final LeaderboardReadCacheService leaderboardReadCacheService;
    private final CourseAccessService courseAccessService;
    private final CourseAccessContextService courseAccessContextService;
    private final CacheInvalidationService cacheInvalidationService;
    private final EntityManager entityManager;
    private final CursorTokenService cursorTokenService;
    private final TransactionTemplate createEnrollmentTransactionTemplate;

    public StudentLearningService(CourseRepository courseRepository,
                                    CourseEnrollmentRepository courseEnrollmentRepository,
                                      LessonProgressRepository lessonProgressRepository,
                                       QuestionRepository questionRepository,
                                       QuizAttemptRepository quizAttemptRepository,
                                       QuizAttemptSessionRepository quizAttemptSessionRepository,
                                       QuestionAnswerRepository questionAnswerRepository,
                                       LearningActivityRepository learningActivityRepository,
                                       StudentQuizGradingService studentQuizGradingService,
                                         StudentStatsService studentStatsService,
                                         LeaderboardReadCacheService leaderboardReadCacheService,
                                         CourseAccessService courseAccessService,
                                         CourseAccessContextService courseAccessContextService,
                                         CacheInvalidationService cacheInvalidationService,
                                         EntityManager entityManager,
                                         CursorTokenService cursorTokenService,
                                        PlatformTransactionManager transactionManager) {
        this.courseRepository = courseRepository;
        this.courseEnrollmentRepository = courseEnrollmentRepository;
        this.lessonProgressRepository = lessonProgressRepository;
        this.questionRepository = questionRepository;
        this.quizAttemptRepository = quizAttemptRepository;
        this.quizAttemptSessionRepository = quizAttemptSessionRepository;
        this.questionAnswerRepository = questionAnswerRepository;
        this.learningActivityRepository = learningActivityRepository;
        this.studentQuizGradingService = studentQuizGradingService;
        this.studentStatsService = studentStatsService;
        this.leaderboardReadCacheService = leaderboardReadCacheService;
        this.courseAccessService = courseAccessService;
        this.courseAccessContextService = courseAccessContextService;
        this.cacheInvalidationService = cacheInvalidationService;
        this.entityManager = entityManager;
        this.cursorTokenService = cursorTokenService;
        this.createEnrollmentTransactionTemplate = new TransactionTemplate(transactionManager);
        this.createEnrollmentTransactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Transactional(readOnly = true)
    public CursorPageResponse<StudentCourseSummaryResponse> listCourses(
            User student,
            String level,
            Long teacherId,
            String query,
            int size,
            String cursor) {
        String normalizedLevel = normalize(level);
        String normalizedQuery = normalize(query);
        Map<String, Object> filters = Map.of(
                "level", normalizedLevel == null ? "" : normalizedLevel,
                "teacherId", teacherId == null ? "" : teacherId,
                "q", normalizedQuery == null ? "" : normalizedQuery);
        String queryParameter = normalizedQuery == null ? "" : normalizedQuery;
        Instant cursorPublishedAt = FIRST_PAGE_DESC_CURSOR_INSTANT;
        Long cursorId = FIRST_PAGE_DESC_CURSOR_ID;
        if (cursor != null && !cursor.isBlank()) {
            CursorTokenService.DecodedCursor decoded = cursorTokenService.decode(
                    cursor, "student-courses", "publishedAtDescIdDesc", filters);
            cursorPublishedAt = Instant.parse(decoded.sortValues().get("publishedAt"));
            cursorId = Long.valueOf(decoded.sortValues().get("id"));
        }
        List<CourseCatalogRow> rows = courseRepository.findStudentCatalogRows(
                ContentStatus.APPROVED,
                normalizedLevel,
                teacherId,
                queryParameter,
                cursorPublishedAt,
                cursorId,
                PageRequest.of(0, size + 1));
        boolean hasNext = rows.size() > size;
        List<CourseCatalogRow> pageRows = hasNext ? rows.subList(0, size) : rows;
        if (pageRows.isEmpty()) {
            return new CursorPageResponse<>(List.of(), null, false, size);
        }
        List<Long> courseIds = pageRows.stream().map(CourseCatalogRow::getId).toList();
        CourseAccessContext accessContext = courseAccessContextService.build(student, courseIds);
        List<StudentCourseSummaryResponse> content = pageRows.stream()
                .map(row -> {
                    CourseAccessStatus accessStatus = accessContext.accessStatus(
                            student, row.getId(), row.getLevel(), row.getPricingType(), row.getTeacherId());
                    return new StudentCourseSummaryResponse(
                            row.getId(),
                            row.getName(),
                            row.getDescription(),
                            row.getType(),
                            row.getLevel(),
                            row.getTeacherId(),
                            row.getTeacherFullName(),
                            row.getTeacherEmail(),
                            row.getTeacherAvatarUrl(),
                            row.getImageUrl(),
                            row.getApprovedTopicCount(),
                            row.getApprovedLessonCount(),
                            row.getApprovedQuestionCount(),
                            row.getPublishedAt(),
                            row.getPricingType(),
                            row.getPriceAmountVnd(),
                            accessStatus,
                            accessReason(accessStatus),
                            accessContext.enrolledCourseIds().contains(row.getId()));
                })
                .toList();
        String nextCursor = null;
        if (hasNext) {
            CourseCatalogRow last = pageRows.get(pageRows.size() - 1);
            nextCursor = cursorTokenService.encode(
                    "student-courses",
                    "publishedAtDescIdDesc",
                    filters,
                    Map.of("publishedAt", last.getPublishedAt().toString(), "id", last.getId()));
        }
        return new CursorPageResponse<>(content, nextCursor, hasNext, size);
    }

    @Transactional
    public StudentEnrollmentResponse enroll(User student, Long courseId) {
        // Student-visible courses only: approved, published, and containing at least one approved
        // non-placement lesson. This closes direct-ID enrollment into the placement bank.
        Course course = courseRepository.findStudentDetailByIdAndStatus(courseId, ContentStatus.APPROVED)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Course not found."));
        if (!courseAccessService.canEnroll(student, course)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Course access is required.");
        }

        CourseEnrollment enrollment = courseEnrollmentRepository.findByUserAndCourse(student, course)
                .orElseGet(() -> findOrCreateEnrollment(student, course));
        StudentEnrollmentResponse response = StudentEnrollmentResponse.from(enrollment);
        cacheInvalidationService.evictStudentLearning(student.getId());
        cacheInvalidationService.evictAdminDashboard();
        return response;
    }

    @Transactional
    public StudentStatsResponse getStats(User student) {
        return studentStatsService.getStats(student);
    }

    @Transactional(readOnly = true)
    public StudentDashboardResponse getDashboard(User student) {
        StudentStatsResponse stats = getStats(student);
        long totalEnrollments = courseEnrollmentRepository.countByUserAndCourseStatus(student, ContentStatus.APPROVED);
        long activeEnrollments = courseEnrollmentRepository.countByUserAndStatusInAndCourseStatus(
                student, List.of(EnrollmentStatus.ACTIVE), ContentStatus.APPROVED);
        long completedLessons = lessonProgressRepository.countByUserAndStatus(student, LessonProgressStatus.COMPLETED);

        return new StudentDashboardResponse(
                stats,
                new StudentEnrollmentSummaryResponse(totalEnrollments, activeEnrollments, completedLessons),
                courseEnrollmentRepository.findRecentDashboardCoursesByUser(
                                student, ContentStatus.APPROVED, PageRequest.of(0, 4)).stream()
                        .map(StudentActiveCourseResponse::from)
                        .toList(),
                learningActivityRepository.findRecentByUser(student, PageRequest.of(0, 5)).stream()
                        .map(activity -> new StudentRecentActivityResponse(
                                activity.getId(),
                                activity.getSourceType().name(),
                                activity.getSourceType().name(),
                                activity.getCreatedAt()))
                        .toList(),
                leaderboardReadCacheService.topStudents(5)
        );
    }

    @Transactional(readOnly = true)
    public StudentQuizResponse getLessonQuiz(User student, Long enrollmentId, Long lessonId) {
        CourseEnrollment enrollment = findEnrollment(student, enrollmentId);
        ensureCourseAccess(student, enrollment);
        LessonProgress progress = findLessonProgress(enrollment, lessonId);
        ensureLessonStillApproved(progress);
        if (progress.getStatus() == LessonProgressStatus.LOCKED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Lesson is locked.");
        }

        Lesson lesson = progress.getLesson();
        List<StudentQuizQuestionResponse> questions = questionRepository.findByLessonAndStatusForStudentQuiz(lesson, ContentStatus.APPROVED).stream()
                .map(StudentQuizQuestionResponse::from)
                .toList();
        Integer bestScorePercent = quizAttemptRepository.findBestScorePercent(student, lesson);
        boolean alreadyPassed = quizAttemptRepository.existsByUserAndLessonAndPassedTrue(student, lesson);
        return StudentQuizResponse.from(enrollment.getId(), lesson, bestScorePercent, alreadyPassed, questions);
    }

    @Transactional
    public StartStudentQuizResponse startLessonQuiz(User student, Long enrollmentId, Long lessonId) {
        CourseEnrollment enrollment = findEnrollment(student, enrollmentId);
        ensureCourseAccess(student, enrollment);
        LessonProgress progress = lessonProgressRepository.findForUpdate(enrollment.getId(), lessonId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Lesson not found."));
        ensureLessonStillApproved(progress);
        if (progress.getStatus() == LessonProgressStatus.LOCKED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Lesson is locked.");
        }

        Lesson lesson = progress.getLesson();
        List<StudentQuizQuestionResponse> questions = questionRepository.findByLessonAndStatusForStudentQuiz(lesson, ContentStatus.APPROVED).stream()
                .map(StudentQuizQuestionResponse::from)
                .toList();
        Integer bestScorePercent = quizAttemptRepository.findBestScorePercent(student, lesson);
        boolean alreadyPassed = quizAttemptRepository.existsByUserAndLessonAndPassedTrue(student, lesson);

        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        Instant graceBoundary = now.minus(SESSION_GRACE);
        QuizAttemptSession activeSession = null;
        for (QuizAttemptSession session : quizAttemptSessionRepository.findUnsubmittedOrdered(student, enrollment, lesson)) {
            if (!session.getExpiresAt().isAfter(graceBoundary)) {
                quizAttemptSessionRepository.delete(session);
            } else if (session.getExpiresAt().isAfter(now)) {
                if (activeSession == null) {
                    activeSession = session;
                } else {
                    quizAttemptSessionRepository.delete(session);
                }
            }
        }
        if (activeSession == null) {
            activeSession = new QuizAttemptSession();
            activeSession.setUser(student);
            activeSession.setCourseEnrollment(enrollment);
            activeSession.setLesson(lesson);
            activeSession.setStartedAt(now);
            activeSession.setExpiresAt(now.plus(SESSION_TTL));
            activeSession = quizAttemptSessionRepository.save(activeSession);
        }

        return new StartStudentQuizResponse(
                StudentQuizResponse.from(enrollment.getId(), lesson, bestScorePercent, alreadyPassed, questions),
                QuizAttemptSessionResponse.from(activeSession)
        );
    }

    @Transactional
    public SubmitQuizResponse submitLessonQuiz(User student, Long enrollmentId, Long lessonId, SubmitQuizRequest request) {
        CourseEnrollment enrollment = findEnrollment(student, enrollmentId);
        ensureCourseAccess(student, enrollment);
        LessonProgress progress = lessonProgressRepository.findForUpdate(enrollment.getId(), lessonId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Lesson not found."));
        ensureLessonStillApproved(progress);
        if (progress.getStatus() == LessonProgressStatus.LOCKED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Lesson is locked.");
        }

        Lesson lesson = progress.getLesson();
        QuizAttemptSession session = quizAttemptSessionRepository
                .findByIdAndUserForUpdate(request.attemptSessionId(), student)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Quiz session not found."));
        if (!session.getCourseEnrollment().getId().equals(enrollment.getId())
                || !session.getLesson().getId().equals(lesson.getId())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Quiz session not found.");
        }
        if (session.getSubmittedAttempt() != null) {
            throw new ApiException(HttpStatus.CONFLICT, "Quiz session has already been submitted.");
        }
        Instant submittedAt = Instant.now();
        long elapsed = Math.max(0, Duration.between(session.getStartedAt(), submittedAt).toSeconds());
        int durationSeconds = (int) Math.min(7200, elapsed);

        List<Question> questions = questionRepository.findByLessonAndStatusForStudentQuiz(lesson, ContentStatus.APPROVED);
        StudentQuizGradingResult gradingResult = studentQuizGradingService.grade(lesson, questions, request);
        boolean alreadyPassed = quizAttemptRepository.existsByUserAndLessonAndPassedTrue(student, lesson);
        int questionXp = gradingResult.answers().stream()
                .filter(StudentQuestionGradingResult::correct)
                .mapToInt(answerResult -> answerResult.question().getXpReward())
                .sum();
        int potentialAttemptXp = gradingResult.passed() ? lesson.getXpReward() + questionXp : 0;
        boolean shouldAttemptAwardXp = gradingResult.passed() && !alreadyPassed;
        if (gradingResult.passed() && !alreadyPassed) {
            // Stats creation recovery clears the persistence context, so do it before pending quiz changes exist.
            studentStatsService.getOrCreateStats(student);
            if (!entityManager.contains(progress)) {
                progress = lessonProgressRepository.findForUpdate(enrollment.getId(), lessonId)
                        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Lesson not found."));
                lesson = progress.getLesson();
                enrollment = courseEnrollmentRepository.findById(enrollment.getId())
                        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Enrollment not found."));
            }
        }

        QuizAttempt attempt = new QuizAttempt();
        attempt.setUser(student);
        attempt.setCourseEnrollment(enrollment);
        attempt.setLesson(lesson);
        attempt.setStatus(QuizAttemptStatus.SUBMITTED);
        attempt.setScorePercent(gradingResult.scorePercent());
        attempt.setPassed(gradingResult.passed());
        attempt.setEarnedXp(0);
        attempt.setSubmittedAt(submittedAt);
        attempt.setDurationSeconds(durationSeconds);
        for (StudentQuestionGradingResult answerResult : gradingResult.answers()) {
            QuestionAnswer answer = new QuestionAnswer();
            answer.setQuizAttempt(attempt);
            answer.setQuestion(answerResult.question());
            answer.setAnswerText(answerResult.answer() == null ? null : answerResult.answer().answerText());
            answer.setSelectedOption(answerResult.selectedOption());
            answer.setCorrect(answerResult.correct());
            answer.setScorePercent(answerResult.scorePercent());
            answer.setEarnedXp(0);
            answer.setGradingMethod(answerResult.gradingMethod());
            answer.setFeedback(answerResult.feedback());
            answer.setAnswerEventOrder(questionAnswerRepository.nextAnswerEventOrder());
            attempt.getAnswers().add(answer);
        }
        QuizAttempt savedAttempt = quizAttemptRepository.save(attempt);

        Long unlockedNextLessonId = null;
        StudentStatsResponse stats;
        boolean xpAwarded = false;

        if (gradingResult.passed()) {
            if (progress.getStatus() != LessonProgressStatus.COMPLETED) {
                Instant now = Instant.now();
                if (progress.getStartedAt() == null) {
                    progress.setStartedAt(now);
                }
                if (progress.getCompletedAt() == null) {
                    progress.setCompletedAt(now);
                }
                progress.setProgressPercent(100);
                progress.setStatus(LessonProgressStatus.COMPLETED);
                lessonProgressRepository.save(progress);
                recomputeEnrollmentProgress(enrollment);
                unlockedNextLessonId = unlockNextLessonAndReturnId(enrollment);
            }
            if (shouldAttemptAwardXp) {
                StudentStatsAwardResult awardResult = studentStatsService.awardLessonPass(student, lesson.getId(), potentialAttemptXp);
                stats = awardResult.stats();
                xpAwarded = awardResult.xpAwarded();
                if (xpAwarded) {
                    savedAttempt.setEarnedXp(potentialAttemptXp);
                    savedAttempt.getAnswers().forEach(answer -> {
                        if (answer.isCorrect()) {
                            answer.setEarnedXp(answer.getQuestion().getXpReward());
                        }
                    });
                    savedAttempt = quizAttemptRepository.saveAndFlush(savedAttempt);
                }
            } else {
                stats = studentStatsService.getStats(student);
            }
        } else {
            if (progress.getStatus() == LessonProgressStatus.UNLOCKED) {
                progress.setStatus(LessonProgressStatus.IN_PROGRESS);
                if (progress.getStartedAt() == null) {
                    progress.setStartedAt(Instant.now());
                }
                lessonProgressRepository.save(progress);
            }
            stats = studentStatsService.getStats(student);
        }

        if (!entityManager.contains(session)) {
            session = quizAttemptSessionRepository.findById(session.getId())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Quiz session not found."));
        }
        session.setSubmittedAttempt(savedAttempt);
        quizAttemptSessionRepository.save(session);
        for (QuizAttemptSession otherSession : quizAttemptSessionRepository.findUnsubmittedOrdered(student, enrollment, lesson)) {
            if (!otherSession.getId().equals(session.getId())) {
                quizAttemptSessionRepository.delete(otherSession);
            }
        }

        int failedAttemptCount = (int) quizAttemptRepository.countByUserAndLessonAndPassedFalse(student, lesson);
        boolean fullReviewAvailable = QuizReviewPolicy.isFullReviewAvailable(
                alreadyPassed || gradingResult.passed(), failedAttemptCount);
        SubmitQuizResponse response = new SubmitQuizResponse(
                savedAttempt.getId(),
                enrollment.getId(),
                lesson.getId(),
                gradingResult.scorePercent(),
                gradingResult.passed(),
                fullReviewAvailable,
                failedAttemptCount,
                QuizReviewPolicy.FAILED_ATTEMPTS_FOR_FULL_REVIEW,
                savedAttempt.getEarnedXp(),
                xpAwarded,
                StudentQuizProgressResponse.from(progress, enrollment, unlockedNextLessonId),
                stats,
                savedAttempt.getAnswers().stream()
                        .map(answer -> toAnswerResponse(answer, fullReviewAvailable))
                        .toList()
        );
        cacheInvalidationService.evictStudentLearning(student.getId());
        if (xpAwarded) {
            cacheInvalidationService.evictLeaderboard();
            cacheInvalidationService.evictAdminDashboard();
        }
        return response;
    }

    @Transactional(readOnly = true)
    public StudentQuizAttemptResponse getQuizAttempt(User student, Long attemptId) {
        QuizAttempt attempt = quizAttemptRepository.findByIdAndUser(attemptId, student)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Quiz attempt not found."));
        if (attempt.getLesson() == null || attempt.getLesson().isPlacementTest()) {
            // A historical attempt on a placement lesson would expose quiz feedback (correct option,
            // explanation) that the placement flow deliberately withholds. Treat it as absent.
            throw new ApiException(HttpStatus.NOT_FOUND, "Quiz attempt not found.");
        }
        CourseEnrollment enrollment = attempt.getCourseEnrollment();
        ensureCourseAccess(student, enrollment);
        LessonProgress progress = findLessonProgress(enrollment, attempt.getLesson().getId());
        List<QuestionAnswer> answers = questionAnswerRepository.findByQuizAttemptOrderByQuestionOrderIndexAscQuestionIdAsc(attempt);
        boolean hasPassedAttempt = quizAttemptRepository.existsByUserAndLessonAndPassedTrue(
                attempt.getUser(), attempt.getLesson());
        int failedAttemptCount = (int) quizAttemptRepository.countByUserAndLessonAndPassedFalse(
                attempt.getUser(), attempt.getLesson());
        boolean fullReviewAvailable = QuizReviewPolicy.isFullReviewAvailable(hasPassedAttempt, failedAttemptCount);

        return new StudentQuizAttemptResponse(
                attempt.getId(),
                enrollment.getId(),
                attempt.getLesson().getId(),
                attempt.getScorePercent(),
                attempt.isPassed(),
                fullReviewAvailable,
                failedAttemptCount,
                QuizReviewPolicy.FAILED_ATTEMPTS_FOR_FULL_REVIEW,
                attempt.getEarnedXp(),
                StudentQuizProgressResponse.from(progress, enrollment, null),
                studentStatsService.getStats(student),
                answers.stream()
                        .map(answer -> toAnswerResponse(answer, fullReviewAvailable))
                        .toList()
        );
    }

    @Transactional(readOnly = true)
    public CursorPageResponse<StudentEnrollmentResponse> listEnrollments(User student, int size, String cursor) {
        Map<String, Object> filters = Map.of();
        Instant cursorEnrolledAt = FIRST_PAGE_DESC_CURSOR_INSTANT;
        Long cursorId = FIRST_PAGE_DESC_CURSOR_ID;
        if (cursor != null && !cursor.isBlank()) {
            CursorTokenService.DecodedCursor decoded = cursorTokenService.decode(
                    cursor, "student-enrollments", "enrolledAtDescIdDesc", filters);
            cursorEnrolledAt = Instant.parse(decoded.sortValues().get("enrolledAt"));
            cursorId = Long.valueOf(decoded.sortValues().get("id"));
        }
        List<Long> ids = courseEnrollmentRepository.findPageIdsByUser(
                student, ContentStatus.APPROVED, cursorEnrolledAt, cursorId, PageRequest.of(0, size + 1));
        boolean hasNext = ids.size() > size;
        List<Long> pageIds = hasNext ? ids.subList(0, size) : ids;
        if (pageIds.isEmpty()) {
            return new CursorPageResponse<>(List.of(), null, false, size);
        }
        Map<Long, CourseEnrollment> details = courseEnrollmentRepository
                .findByUserWithDetailsByIds(student, pageIds)
                .stream()
                .collect(java.util.stream.Collectors.toMap(CourseEnrollment::getId, enrollment -> enrollment));
        List<StudentEnrollmentResponse> content = pageIds.stream()
                .map(details::get)
                .filter(java.util.Objects::nonNull)
                .map(StudentEnrollmentResponse::from)
                .toList();
        String nextCursor = null;
        if (hasNext) {
            CourseEnrollment last = details.get(pageIds.get(pageIds.size() - 1));
            nextCursor = cursorTokenService.encode(
                    "student-enrollments",
                    "enrolledAtDescIdDesc",
                    filters,
                    Map.of("enrolledAt", last.getEnrolledAt().toString(), "id", last.getId()));
        }
        return new CursorPageResponse<>(content, nextCursor, hasNext, size);
    }

    @Transactional(readOnly = true)
    public SharedStudentCourseDetailResponse getSharedCourseDetail(Long courseId) {
        Course course = courseRepository.findStudentDetailByIdAndStatus(courseId, ContentStatus.APPROVED)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Course not found."));
        return SharedStudentCourseDetailResponse.from(course);
    }

    @Transactional(readOnly = true)
    public StudentCourseDetailResponse getCourse(User student, Long courseId, SharedStudentCourseDetailResponse shared) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Course not found."));
        if (course.getStatus() != ContentStatus.APPROVED) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Course not found.");
        }
        CourseEnrollment enrollment = courseEnrollmentRepository.findByUserAndCourse(student, course).orElse(null);
        CourseAccessStatus accessStatus = courseAccessService.accessStatus(student, course);
        return StudentCourseDetailResponse.from(shared, accessStatus, accessReason(accessStatus), enrollment);
    }

    @Transactional(readOnly = true)
    public StudentEnrollmentProgressResponse getEnrollmentProgress(User student, Long enrollmentId) {
        CourseEnrollment enrollment = findEnrollment(student, enrollmentId);
        ensureCourseAccess(student, enrollment);
        return StudentEnrollmentProgressResponse.from(enrollment);
    }

    @Transactional
    public StudentEnrollmentProgressResponse startLesson(User student, Long enrollmentId, Long lessonId) {
        CourseEnrollment enrollment = findEnrollment(student, enrollmentId);
        ensureCourseAccess(student, enrollment);
        LessonProgress progress = findLessonProgress(enrollment, lessonId);
        ensureLessonStillApproved(progress);
        if (progress.getStatus() == LessonProgressStatus.LOCKED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Lesson is locked.");
        }
        if (progress.getStatus() == LessonProgressStatus.UNLOCKED) {
            progress.setStatus(LessonProgressStatus.IN_PROGRESS);
            progress.setStartedAt(Instant.now());
            lessonProgressRepository.save(progress);
            cacheInvalidationService.evictStudentLearning(student.getId());
        }
        return StudentEnrollmentProgressResponse.from(enrollment);
    }

    @Transactional
    public StudentEnrollmentProgressResponse completeLesson(User student, Long enrollmentId, Long lessonId) {
        CourseEnrollment enrollment = findEnrollment(student, enrollmentId);
        ensureCourseAccess(student, enrollment);
        LessonProgress progress = findLessonProgress(enrollment, lessonId);
        ensureLessonStillApproved(progress);
        if (progress.getStatus() == LessonProgressStatus.LOCKED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Lesson is locked.");
        }
        if (hasApprovedGradableQuestions(progress.getLesson())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Lesson quiz must be passed.");
        }
        if (progress.getStatus() != LessonProgressStatus.COMPLETED) {
            Instant now = Instant.now();
            if (progress.getStartedAt() == null) {
                progress.setStartedAt(now);
            }
            progress.setCompletedAt(now);
            progress.setProgressPercent(100);
            progress.setStatus(LessonProgressStatus.COMPLETED);
            lessonProgressRepository.save(progress);
            recomputeEnrollmentProgress(enrollment);
            unlockNextLessonAndReturnId(enrollment);
            cacheInvalidationService.evictStudentLearning(student.getId());
        }
        return StudentEnrollmentProgressResponse.from(enrollment);
    }

    private CourseEnrollment findOrCreateEnrollment(User student, Course course) {
        try {
            return createEnrollmentTransactionTemplate.execute(status -> createEnrollment(student, course));
        } catch (DataIntegrityViolationException ex) {
            entityManager.clear();
            return courseEnrollmentRepository.findByUserAndCourse(student, course)
                    .orElseThrow(() -> ex);
        }
    }

    public CourseEnrollment createEnrollment(User student, Course course) {
        CourseEnrollment enrollment = new CourseEnrollment();
        enrollment.setUser(student);
        enrollment.setCourse(course);
        enrollment.setStatus(EnrollmentStatus.ACTIVE);
        enrollment.setProgressPercent(0);

        List<Lesson> lessons = orderedApprovedLessons(course);
        for (int index = 0; index < lessons.size(); index++) {
            LessonProgress progress = new LessonProgress();
            progress.setUser(student);
            progress.setCourseEnrollment(enrollment);
            progress.setLesson(lessons.get(index));
            progress.setStatus(index == 0 ? LessonProgressStatus.UNLOCKED : LessonProgressStatus.LOCKED);
            progress.setProgressPercent(0);
            enrollment.getLessonProgress().add(progress);
        }

        return courseEnrollmentRepository.saveAndFlush(enrollment);
    }

    public List<Lesson> orderedApprovedLessons(Course course) {
        return course.getTopics().stream()
                .sorted(Comparator.comparingInt(Topic::getOrderIndex).thenComparing(Topic::getId))
                .flatMap(topic -> topic.getLessons().stream()
                        .filter(lesson -> lesson.getStatus() == ContentStatus.APPROVED)
                        .sorted(Comparator.comparingInt(Lesson::getOrderIndex).thenComparing(Lesson::getId)))
                .toList();
    }

    private CourseEnrollment findEnrollment(User student, Long enrollmentId) {
        return courseEnrollmentRepository.findByIdAndUser(enrollmentId, student)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Enrollment not found."));
    }

    private void ensureCourseAccess(User student, CourseEnrollment enrollment) {
        if (enrollment.getCourse().getStatus() != ContentStatus.APPROVED) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Course not found.");
        }
        if (!courseAccessService.canEnroll(student, enrollment.getCourse())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Course access is required.");
        }
    }

    private LessonProgress findLessonProgress(CourseEnrollment enrollment, Long lessonId) {
        return enrollment.getLessonProgress().stream()
                .filter(progress -> progress.getLesson().getId().equals(lessonId))
                .findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Lesson not found."));
    }

    private void ensureLessonStillApproved(LessonProgress progress) {
        Lesson lesson = progress.getLesson();
        if (lesson.getStatus() != ContentStatus.APPROVED
                || lesson.getTopic().getCourse().getStatus() != ContentStatus.APPROVED
                || lesson.isPlacementTest()) {
            // Placement lessons belong to the assessment bank, never to ordinary lesson progress.
            // A stale enrollment must not expose their questions or feedback.
            throw new ApiException(HttpStatus.NOT_FOUND, "Lesson not found.");
        }
    }

    private boolean hasApprovedGradableQuestions(Lesson lesson) {
        return questionRepository.findByLessonAndStatusForStudentQuiz(lesson, ContentStatus.APPROVED).stream()
                .anyMatch(question -> question.getType() != QuestionType.PRONUNCIATION);
    }

    private void recomputeEnrollmentProgress(CourseEnrollment enrollment) {
        long total = enrollment.getLessonProgress().size();
        long completed = enrollment.getLessonProgress().stream()
                .filter(progress -> progress.getStatus() == LessonProgressStatus.COMPLETED)
                .count();
        int percent = total == 0 ? 0 : (int) Math.round((completed * 100.0) / total);
        enrollment.setProgressPercent(percent);
        if (total > 0 && completed == total) {
            enrollment.setStatus(EnrollmentStatus.COMPLETED);
            if (enrollment.getCompletedAt() == null) {
                enrollment.setCompletedAt(Instant.now());
            }
        }
        courseEnrollmentRepository.save(enrollment);
    }

    private Long unlockNextLessonAndReturnId(CourseEnrollment enrollment) {
        List<LessonProgress> ordered = orderedProgress(enrollment);
        for (int index = 0; index < ordered.size(); index++) {
            LessonProgress current = ordered.get(index);
            if (current.getStatus() == LessonProgressStatus.COMPLETED && index + 1 < ordered.size()) {
                LessonProgress next = ordered.get(index + 1);
                if (next.getStatus() == LessonProgressStatus.LOCKED) {
                    next.setStatus(LessonProgressStatus.UNLOCKED);
                    lessonProgressRepository.save(next);
                    return next.getLesson().getId();
                }
            }
        }
        return null;
    }

    private List<LessonProgress> orderedProgress(CourseEnrollment enrollment) {
        return enrollment.getLessonProgress().stream()
                .sorted(Comparator
                        .comparingInt((LessonProgress progress) -> progress.getLesson().getTopic().getOrderIndex())
                        .thenComparing(progress -> progress.getLesson().getTopic().getId())
                        .thenComparingInt(progress -> progress.getLesson().getOrderIndex())
                        .thenComparing(progress -> progress.getLesson().getId()))
                .toList();
    }

    private StudentQuizAnswerResultResponse toAnswerResponse(QuestionAnswer answer, boolean fullReviewAvailable) {
        Question question = answer.getQuestion();
        QuestionOption selectedOption = answer.getSelectedOption();
        if (!fullReviewAvailable) {
            return new StudentQuizAnswerResultResponse(
                    question.getId(),
                    question.getType().name(),
                    question.getQuestionText(),
                    answer.getAnswerText(),
                    selectedOption == null ? null : selectedOption.getId(),
                    selectedOption == null ? null : selectedOption.getOptionText(),
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null
            );
        }
        return new StudentQuizAnswerResultResponse(
                question.getId(),
                question.getType().name(),
                question.getQuestionText(),
                answer.getAnswerText(),
                selectedOption == null ? null : selectedOption.getId(),
                selectedOption == null ? null : selectedOption.getOptionText(),
                answer.isCorrect(),
                answer.getScorePercent(),
                answer.getEarnedXp(),
                answer.getGradingMethod().name(),
                answer.getFeedback(),
                usesOptionGrading(question) ? null : question.getCorrectAnswer(),
                usesOptionGrading(question) ? correctOptionId(question) : null,
                usesOptionGrading(question) ? correctOptionText(question) : null,
                question.getExplanation()
        );
    }

    private boolean usesOptionGrading(Question question) {
        return question.getType() == QuestionType.MULTIPLE_CHOICE
                || (question.getType() == QuestionType.TRUE_FALSE && question.getOptions().stream().anyMatch(QuestionOption::isActive));
    }

    private Long correctOptionId(Question question) {
        return question.getOptions().stream()
                .filter(QuestionOption::isActive)
                .filter(QuestionOption::isCorrect)
                .findFirst()
                .map(QuestionOption::getId)
                .orElse(null);
    }

    private String correctOptionText(Question question) {
        return question.getOptions().stream()
                .filter(QuestionOption::isActive)
                .filter(QuestionOption::isCorrect)
                .findFirst()
                .map(QuestionOption::getOptionText)
                .orElse(null);
    }

    private StudentCourseSummaryResponse toCourseSummary(User student, Course course) {
        List<Lesson> approvedLessons = orderedApprovedLessons(course);
        CourseAccessStatus accessStatus = courseAccessService.accessStatus(student, course);
        long approvedTopicCount = course.getTopics().stream()
                .filter(topic -> topic.getLessons().stream()
                        .anyMatch(lesson -> lesson.getStatus() == ContentStatus.APPROVED))
                .count();
        long approvedQuestionCount = approvedLessons.stream()
                .flatMap(lesson -> lesson.getQuestions().stream())
                .filter(question -> question.getStatus() == ContentStatus.APPROVED)
                .count();

        return new StudentCourseSummaryResponse(
                course.getId(),
                course.getName(),
                course.getDescription(),
                course.getType(),
                course.getLevel(),
                course.getTeacher().getId(),
                course.getTeacher().getFullName(),
                course.getTeacher().getEmail(),
                course.getTeacher().getAvatarUrl(),
                course.getImageUrl(),
                approvedTopicCount,
                approvedLessons.size(),
                approvedQuestionCount,
                course.getPublishedAt(),
                course.getPricingType(),
                course.getPriceAmountVnd(),
                accessStatus,
                accessReason(accessStatus),
                courseEnrollmentRepository.existsByUserAndCourse(student, course)
        );
    }

    private String accessReason(CourseAccessStatus accessStatus) {
        return switch (accessStatus) {
            case FREE -> "Course is free.";
            case OWNED -> "Course is unlocked.";
            case LOCKED -> "Purchase is required.";
        };
    }

    private String normalize(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
