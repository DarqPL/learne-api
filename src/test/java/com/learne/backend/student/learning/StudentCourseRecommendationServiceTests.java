package com.learne.backend.student.learning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.learne.backend.domain.auth.User;
import com.learne.backend.domain.auth.UserRole;
import com.learne.backend.monetization.enums.AiUsageFeature;
import com.learne.backend.monetization.service.AiUsageGuard;
import com.learne.backend.shared.api.ApiException;
import com.learne.backend.student.learning.ai.AiCourseRecommendationRequest;
import com.learne.backend.student.learning.ai.AiCourseRecommendationResponse;
import com.learne.backend.student.learning.ai.AiLearningPathClient;
import com.learne.backend.student.learning.dto.CourseRecommendationPathResponse;
import com.learne.backend.student.learning.dto.GenerateCourseRecommendationsRequest;
import com.learne.backend.student.learning.entity.CourseEnrollment;
import com.learne.backend.student.learning.entity.CourseRecommendationPath;
import com.learne.backend.student.learning.entity.PlacementAttempt;
import com.learne.backend.student.learning.entity.PlacementAttemptAnswer;
import com.learne.backend.student.learning.entity.PlacementAttemptQuestion;
import com.learne.backend.student.learning.entity.QuestionAnswer;
import com.learne.backend.student.learning.entity.QuizAttempt;
import com.learne.backend.student.learning.enums.EnrollmentStatus;
import com.learne.backend.student.learning.enums.GradingMethod;
import com.learne.backend.student.learning.enums.LearningPathSource;
import com.learne.backend.student.learning.enums.LearningPathStatus;
import com.learne.backend.student.learning.enums.PlacementAttemptStatus;
import com.learne.backend.student.learning.enums.QuizAttemptStatus;
import com.learne.backend.student.learning.repository.CourseEnrollmentRepository;
import com.learne.backend.student.learning.repository.CourseRecommendationItemRepository;
import com.learne.backend.student.learning.repository.CourseRecommendationCoverageRow;
import com.learne.backend.student.learning.repository.CourseRecommendationPathRepository;
import com.learne.backend.student.learning.repository.PlacementAttemptRepository;
import com.learne.backend.student.learning.repository.QuestionAnswerRepository;
import com.learne.backend.student.learning.repository.QuizAttemptRepository;
import com.learne.backend.student.learning.service.RecommendationEvidenceBuilder;
import com.learne.backend.student.learning.service.RecommendationGuidanceBuilder;
import com.learne.backend.student.learning.service.StudentCourseRecommendationService;
import com.learne.backend.teacher.content.entity.Course;
import com.learne.backend.teacher.content.entity.Lesson;
import com.learne.backend.teacher.content.entity.Question;
import com.learne.backend.teacher.content.entity.Topic;
import com.learne.backend.teacher.content.enums.CefrLevel;
import com.learne.backend.teacher.content.enums.ContentStatus;
import com.learne.backend.teacher.content.enums.CourseType;
import com.learne.backend.teacher.content.enums.QuestionType;
import com.learne.backend.teacher.content.enums.SkillType;
import com.learne.backend.teacher.content.repository.CourseRepository;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.ObjectMapper;

@ExtendWith(MockitoExtension.class)
class StudentCourseRecommendationServiceTests {
    @Mock private CourseRepository courseRepository;
    @Mock private CourseEnrollmentRepository courseEnrollmentRepository;
    @Mock private PlacementAttemptRepository placementAttemptRepository;
    @Mock private QuestionAnswerRepository questionAnswerRepository;
    @Mock private QuizAttemptRepository quizAttemptRepository;
    @Mock private CourseRecommendationPathRepository courseRecommendationPathRepository;
    @Mock private CourseRecommendationItemRepository courseRecommendationItemRepository;
    @Mock private AiLearningPathClient aiLearningPathClient;
    @Mock private AiUsageGuard aiUsageGuard;

    @Test
    void generateArchivesPreviousActivePathAndMapsRecommendedCourses() throws Exception {
        User student = user(1L, "Student User", UserRole.STUDENT);
        User teacher = user(2L, "Teacher User", UserRole.TEACHER);
        Course grammarCourse = course(10L, "Grammar Course", teacher, CourseType.GRAMMAR);
        Course vocabularyCourse = course(11L, "Vocabulary Course", teacher, CourseType.VOCABULARY);
        CourseRecommendationPath existingPath = recommendationPath(30L, student);
        PlacementAttempt attempt = placementAttempt(40L, student);
        CourseEnrollment enrollment = enrollment(50L, student, grammarCourse, EnrollmentStatus.ACTIVE);

        when(placementAttemptRepository.findByUserAndStatus(student, PlacementAttemptStatus.SUBMITTED))
                .thenReturn(List.of(attempt));
        when(courseRepository.findApprovedCourseRecommendationCandidates(ContentStatus.APPROVED))
                .thenReturn(List.of(grammarCourse, vocabularyCourse));
        when(courseEnrollmentRepository.findByUserWithDetailsOrderByEnrolledAtDescIdDesc(student))
                .thenReturn(List.of(enrollment));
        when(aiLearningPathClient.generateCourseRecommendations(any(AiCourseRecommendationRequest.class)))
                .thenReturn(new AiCourseRecommendationResponse(List.of("grammar"), List.of(
                        new AiCourseRecommendationResponse.RecommendationPayload(
                                grammarCourse.getId(), new BigDecimal("0.9200"), "Grammar fit"),
                        new AiCourseRecommendationResponse.RecommendationPayload(
                                vocabularyCourse.getId(), new BigDecimal("0.8100"), "Vocabulary fit"))));
        when(courseRecommendationPathRepository.findByUserAndStatusForUpdate(student, LearningPathStatus.ACTIVE))
                .thenReturn(List.of(existingPath));
        when(courseRecommendationPathRepository.save(any(CourseRecommendationPath.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        CourseRecommendationPathResponse response = service().generate(student, new GenerateCourseRecommendationsRequest(8));

        assertThat(existingPath.getStatus()).isEqualTo(LearningPathStatus.ARCHIVED);
        assertThat(response.status()).isEqualTo("ACTIVE");
        assertThat(response.source()).isEqualTo("AI_SERVICE");
        assertThat(response.weaknesses()).containsExactly("grammar");
        assertThat(response.items()).hasSize(2);
        assertThat(response.items().getFirst().courseId()).isEqualTo(grammarCourse.getId());
        assertThat(response.items().getFirst().courseTitle()).isEqualTo("Grammar Course");
        assertThat(response.items().getFirst().enrolled()).isTrue();
        assertThat(response.items().getFirst().enrollmentStatus()).isEqualTo("ACTIVE");
        assertThat(response.items().getFirst().sequenceOrder()).isEqualTo(1);
        assertThat(response.items().getFirst().reason()).isEqualTo("Grammar fit");
    }

    @Test
    void generateDiscardsOutOfSetAiCourseIdsAndReturnsNoMatchWhenNoneRemain() throws Exception {
        User student = user(1L, "Student User", UserRole.STUDENT);
        User teacher = user(2L, "Teacher User", UserRole.TEACHER);
        Course course = course(10L, "Grammar Course", teacher, CourseType.GRAMMAR);
        when(placementAttemptRepository.findByUserAndStatus(student, PlacementAttemptStatus.SUBMITTED))
                .thenReturn(List.of(placementAttempt(40L, student)));
        when(courseRepository.findApprovedCourseRecommendationCandidates(ContentStatus.APPROVED)).thenReturn(List.of(course));
        when(courseEnrollmentRepository.findByUserWithDetailsOrderByEnrolledAtDescIdDesc(student)).thenReturn(List.of());
        when(aiLearningPathClient.generateCourseRecommendations(any(AiCourseRecommendationRequest.class)))
                .thenReturn(new AiCourseRecommendationResponse(List.of(), List.of(
                        new AiCourseRecommendationResponse.RecommendationPayload(999L, BigDecimal.ONE, "Invalid"))));

        CourseRecommendationPathResponse response = service().generate(student, new GenerateCourseRecommendationsRequest(8));

        assertThat(response.status()).isEqualTo("NO_MATCH");
        assertThat(response.items()).isEmpty();
        verify(courseRecommendationPathRepository, never()).save(any(CourseRecommendationPath.class));
    }

    @Test
    void generateKeepsValidAiCourseIdsWhenUnknownIdsAreAlsoReturned() throws Exception {
        User student = user(1L, "Student User", UserRole.STUDENT);
        User teacher = user(2L, "Teacher User", UserRole.TEACHER);
        Course course = course(10L, "Grammar Course", teacher, CourseType.GRAMMAR);
        when(placementAttemptRepository.findByUserAndStatus(student, PlacementAttemptStatus.SUBMITTED))
                .thenReturn(List.of(placementAttempt(40L, student)));
        when(courseRepository.findApprovedCourseRecommendationCandidates(ContentStatus.APPROVED)).thenReturn(List.of(course));
        when(courseEnrollmentRepository.findByUserWithDetailsOrderByEnrolledAtDescIdDesc(student)).thenReturn(List.of());
        when(aiLearningPathClient.generateCourseRecommendations(any(AiCourseRecommendationRequest.class)))
                .thenReturn(new AiCourseRecommendationResponse(List.of(), List.of(
                        new AiCourseRecommendationResponse.RecommendationPayload(999L, BigDecimal.ONE, "Unknown"),
                        new AiCourseRecommendationResponse.RecommendationPayload(
                                course.getId(), BigDecimal.ONE, "Valid"))));
        when(courseRecommendationPathRepository.findByUserAndStatusForUpdate(student, LearningPathStatus.ACTIVE))
                .thenReturn(List.of());
        when(courseRecommendationPathRepository.save(any(CourseRecommendationPath.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        CourseRecommendationPathResponse response = service().generate(student, new GenerateCourseRecommendationsRequest(8));

        assertThat(response.status()).isEqualTo("ACTIVE");
        assertThat(response.items()).extracting(item -> item.courseId()).containsExactly(course.getId());
    }

    @Test
    void generateIncludesWeakKnowledgePointsInAiSkillStatsForLegacyPlacement() throws Exception {
        User student = user(1L, "Student User", UserRole.STUDENT);
        User teacher = user(2L, "Teacher User", UserRole.TEACHER);
        Course course = course(10L, "Grammar Course", teacher, CourseType.GRAMMAR);
        PlacementAttempt attempt = placementAttempt(40L, student);
        addPlacementAnswer(attempt, 100L, "GRAMMAR", "present simple", false, 0);
        addPlacementAnswer(attempt, 101L, "GRAMMAR", "present simple", false, 0);
        addPlacementAnswer(attempt, 102L, "GRAMMAR", " ", false, 0);
        addPlacementAnswer(attempt, 103L, "GRAMMAR", "articles", true, 100);
        when(placementAttemptRepository.findByUserAndStatus(student, PlacementAttemptStatus.SUBMITTED))
                .thenReturn(List.of(attempt));
        when(courseRepository.findApprovedCourseRecommendationCandidates(ContentStatus.APPROVED)).thenReturn(List.of(course));
        when(courseEnrollmentRepository.findByUserWithDetailsOrderByEnrolledAtDescIdDesc(student)).thenReturn(List.of());
        when(aiLearningPathClient.generateCourseRecommendations(any(AiCourseRecommendationRequest.class)))
                .thenReturn(new AiCourseRecommendationResponse(List.of(), List.of(
                        new AiCourseRecommendationResponse.RecommendationPayload(course.getId(), BigDecimal.ONE, "Fit"))));
        when(courseRecommendationPathRepository.findByUserAndStatusForUpdate(student, LearningPathStatus.ACTIVE)).thenReturn(List.of());
        when(courseRecommendationPathRepository.save(any(CourseRecommendationPath.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service().generate(student, new GenerateCourseRecommendationsRequest(8));

        ArgumentCaptor<AiCourseRecommendationRequest> requestCaptor = ArgumentCaptor.forClass(AiCourseRecommendationRequest.class);
        verify(aiLearningPathClient).generateCourseRecommendations(requestCaptor.capture());
        AiCourseRecommendationRequest request = requestCaptor.getValue();
        assertThat(request.student().correlationId()).isNotBlank();
        assertThat(request.student().level()).isEqualTo("B1");
        assertThat(request.evidenceSource()).isEqualTo("PLACEMENT");
        assertThat(request.writingStatus()).isEqualTo("NOT_ASSESSED");
        assertThat(request.skillProfiles()).isEmpty();
        assertThat(request.skillStats())
                .anySatisfy(stat -> {
                    assertThat(stat.skill()).isEqualTo("GRAMMAR");
                    assertThat(stat.weakKnowledgePoints()).containsExactly("present simple");
                });
    }

    @Test
    void generateUsesAllTwentyFourPlacementCellsForVersionTwoAttempt() throws Exception {
        User student = user(1L, "Student User", UserRole.STUDENT);
        User teacher = user(2L, "Teacher User", UserRole.TEACHER);
        Course course = course(10L, "Grammar Course", teacher, CourseType.GRAMMAR);
        PlacementAttempt attempt = versionTwoPlacementAttempt(40L, student);
        addVersionTwoCells(attempt, true, null);
        stubSuccessfulGeneration(student, attempt, course);

        service().generate(student, new GenerateCourseRecommendationsRequest(8));

        ArgumentCaptor<AiCourseRecommendationRequest> requestCaptor = ArgumentCaptor.forClass(AiCourseRecommendationRequest.class);
        verify(aiLearningPathClient).generateCourseRecommendations(requestCaptor.capture());
        AiCourseRecommendationRequest request = requestCaptor.getValue();

        assertThat(request.evidenceSource()).isEqualTo("PLACEMENT");
        assertThat(request.writingStatus()).isEqualTo("NOT_ASSESSED");
        assertThat(request.assessmentSummary().totalCorrect()).isEqualTo(72);
        assertThat(request.assessmentSummary().totalItems()).isEqualTo(72);
        assertThat(request.assessmentSummary().level()).isNull();
        assertThat(request.student().level()).isNull();
        assertThat(request.student().correlationId()).isNotBlank();
        assertThat(request.skillProfiles()).hasSize(4);
        assertThat(request.skillProfiles().stream().mapToInt(profile -> profile.cells().size()).sum()).isEqualTo(24);
        assertThat(request.skillProfiles().stream()
                .flatMap(profile -> profile.cells().stream())
                .mapToInt(AiCourseRecommendationRequest.SkillCellPayload::totalCount)
                .sum()).isEqualTo(72);
        assertThat(request.skillProfiles().stream()
                .flatMap(profile -> profile.cells().stream())
                .mapToInt(AiCourseRecommendationRequest.SkillCellPayload::answeredCount)
                .sum()).isEqualTo(72);
        assertThat(request.skillStats()).hasSize(4);
        assertThat(request.skillStats())
                .allSatisfy(stat -> {
                    assertThat(stat.correctCount()).isEqualTo(18);
                    assertThat(stat.totalCount()).isEqualTo(18);
                });
    }

    @Test
    void generateDoesNotReportUnansweredPlacementItemsAsWeaknesses() throws Exception {
        User student = user(1L, "Student User", UserRole.STUDENT);
        User teacher = user(2L, "Teacher User", UserRole.TEACHER);
        Course course = course(10L, "Grammar Course", teacher, CourseType.GRAMMAR);
        PlacementAttempt attempt = versionTwoPlacementAttempt(40L, student);
        addVersionTwoCells(attempt, false, null);
        stubSuccessfulGeneration(student, attempt, course);

        service().generate(student, new GenerateCourseRecommendationsRequest(8));

        ArgumentCaptor<AiCourseRecommendationRequest> requestCaptor = ArgumentCaptor.forClass(AiCourseRecommendationRequest.class);
        verify(aiLearningPathClient).generateCourseRecommendations(requestCaptor.capture());
        AiCourseRecommendationRequest request = requestCaptor.getValue();

        assertThat(request.skillProfiles())
                .allSatisfy(profile -> assertThat(profile.weakKnowledgePoints()).isEmpty());
        assertThat(request.skillStats())
                .allSatisfy(stat -> {
                    assertThat(stat.weakKnowledgePoints()).isEmpty();
                    // Skipped skills are sent as answered-based 0/0 with a null score, never as 0/18.
                    assertThat(stat.totalCount()).isZero();
                    assertThat(stat.correctCount()).isZero();
                    assertThat(stat.attempts()).isZero();
                    assertThat(stat.scorePercent()).isNull();
                });
        assertThat(request.skillProfiles().stream()
                .flatMap(profile -> profile.cells().stream())
                .mapToInt(AiCourseRecommendationRequest.SkillCellPayload::totalCount)
                .sum()).isEqualTo(72);
        assertThat(request.skillProfiles().stream()
                .flatMap(profile -> profile.cells().stream())
                .toList())
                .allSatisfy(cell -> assertThat(cell.answeredCount()).isZero());
    }

    @Test
    void generateFailsLoudlyWhenVersionTwoAnswerCorrelationIsIncomplete() throws Exception {
        User student = user(1L, "Student User", UserRole.STUDENT);
        PlacementAttempt attempt = versionTwoPlacementAttempt(40L, student);
        addVersionTwoCells(attempt, true, null);
        Question orphan = new Question();
        setField(orphan, "id", 999999L);
        attempt.getAnswers().getFirst().setQuestion(orphan);
        when(placementAttemptRepository.findByUserAndStatus(student, PlacementAttemptStatus.SUBMITTED))
                .thenReturn(List.of(attempt));

        assertThatThrownBy(() -> service().generate(student, new GenerateCourseRecommendationsRequest(8)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("incomplete answer correlation");
    }

    @Test
    void generateUsesHistoryEvidenceForCompletedEnrollmentWithoutPlacement() throws Exception {
        User student = user(1L, "Student User", UserRole.STUDENT);
        User teacher = user(2L, "Teacher User", UserRole.TEACHER);
        Course completedCourse = course(10L, "Completed Reading", teacher, CourseType.READING);
        Course candidate = course(11L, "Grammar Course", teacher, CourseType.GRAMMAR);
        CourseEnrollment completed = enrollment(50L, student, completedCourse, EnrollmentStatus.COMPLETED);

        when(placementAttemptRepository.findByUserAndStatus(student, PlacementAttemptStatus.SUBMITTED))
                .thenReturn(List.of());
        when(courseEnrollmentRepository.existsByUserAndStatus(student, EnrollmentStatus.COMPLETED)).thenReturn(true);
        when(courseEnrollmentRepository.findByUserWithDetailsOrderByEnrolledAtDescIdDesc(student))
                .thenReturn(List.of(completed));
        when(quizAttemptRepository.findRecentByUserAndStatus(
                org.mockito.ArgumentMatchers.eq(student),
                org.mockito.ArgumentMatchers.eq(QuizAttemptStatus.SUBMITTED),
                any())).thenReturn(List.of());
        when(courseRepository.findApprovedCourseRecommendationCandidates(ContentStatus.APPROVED)).thenReturn(List.of(candidate));
        when(aiLearningPathClient.generateCourseRecommendations(any(AiCourseRecommendationRequest.class)))
                .thenReturn(new AiCourseRecommendationResponse(List.of(), List.of(
                        new AiCourseRecommendationResponse.RecommendationPayload(candidate.getId(), BigDecimal.ONE, "Fit"))));
        when(courseRecommendationPathRepository.findByUserAndStatusForUpdate(student, LearningPathStatus.ACTIVE)).thenReturn(List.of());
        when(courseRecommendationPathRepository.save(any(CourseRecommendationPath.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service().generate(student, new GenerateCourseRecommendationsRequest(8));

        ArgumentCaptor<AiCourseRecommendationRequest> requestCaptor = ArgumentCaptor.forClass(AiCourseRecommendationRequest.class);
        verify(aiLearningPathClient).generateCourseRecommendations(requestCaptor.capture());
        AiCourseRecommendationRequest request = requestCaptor.getValue();

        assertThat(request.evidenceSource()).isEqualTo("LEARNING_HISTORY");
        assertThat(request.assessmentSummary()).isNull();
        assertThat(request.student().level()).isNull();
        assertThat(request.skillProfiles()).isEmpty();
        assertThat(request.writingStatus()).isEqualTo("NOT_ASSESSED");
        assertThat(request.learningHistory().recentCourses())
                .extracting(AiCourseRecommendationRequest.RecentCoursePayload::courseId)
                .containsExactly(completedCourse.getId());
        assertThat(request.learningHistory().recentCourses().getFirst().level()).isEqualTo("A1");
    }

    @Test
    void generateUsesHistoryEvidenceForTwoDistinctSupportedQuizSkills() throws Exception {
        User student = user(1L, "Student User", UserRole.STUDENT);
        User teacher = user(2L, "Teacher User", UserRole.TEACHER);
        Course candidate = course(11L, "Grammar Course", teacher, CourseType.GRAMMAR);
        when(placementAttemptRepository.findByUserAndStatus(student, PlacementAttemptStatus.SUBMITTED))
                .thenReturn(List.of());
        when(courseEnrollmentRepository.existsByUserAndStatus(student, EnrollmentStatus.COMPLETED)).thenReturn(false);
        when(courseEnrollmentRepository.findByUserWithDetailsOrderByEnrolledAtDescIdDesc(student)).thenReturn(List.of());
        when(questionAnswerRepository.findDistinctAnsweredSkillsByUserAndAttemptStatus(
                student, QuizAttemptStatus.SUBMITTED)).thenReturn(List.of(SkillType.GRAMMAR, SkillType.READING));

        QuizAttempt attempt = quizAttempt(70L, student, "Reading lesson", Instant.parse("2026-01-02T00:00:00Z"));
        QuestionAnswer grammarCorrect = quizAnswer(attempt, 200L, "Reading lesson", SkillType.GRAMMAR, "articles", true);
        QuestionAnswer grammarWrong = quizAnswer(attempt, 201L, "Reading lesson", SkillType.GRAMMAR, "present perfect", false);
        QuestionAnswer readingCorrect = quizAnswer(attempt, 202L, "Reading lesson", SkillType.READING, "scanning", true);
        when(quizAttemptRepository.findRecentByUserAndStatus(
                org.mockito.ArgumentMatchers.eq(student),
                org.mockito.ArgumentMatchers.eq(QuizAttemptStatus.SUBMITTED),
                any())).thenReturn(List.of(attempt));
        when(questionAnswerRepository.findRecentSubmittedByAttemptIdsWithQuestion(any()))
                .thenReturn(List.of(grammarCorrect, grammarWrong, readingCorrect));
        when(courseRepository.findApprovedCourseRecommendationCandidates(ContentStatus.APPROVED)).thenReturn(List.of(candidate));
        when(aiLearningPathClient.generateCourseRecommendations(any(AiCourseRecommendationRequest.class)))
                .thenReturn(new AiCourseRecommendationResponse(List.of(), List.of(
                        new AiCourseRecommendationResponse.RecommendationPayload(candidate.getId(), BigDecimal.ONE, "Fit"))));
        when(courseRecommendationPathRepository.findByUserAndStatusForUpdate(student, LearningPathStatus.ACTIVE)).thenReturn(List.of());
        when(courseRecommendationPathRepository.save(any(CourseRecommendationPath.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service().generate(student, new GenerateCourseRecommendationsRequest(8));

        ArgumentCaptor<AiCourseRecommendationRequest> requestCaptor = ArgumentCaptor.forClass(AiCourseRecommendationRequest.class);
        verify(aiLearningPathClient).generateCourseRecommendations(requestCaptor.capture());
        AiCourseRecommendationRequest request = requestCaptor.getValue();

        assertThat(request.evidenceSource()).isEqualTo("LEARNING_HISTORY");
        assertThat(request.assessmentSummary()).isNull();
        assertThat(request.student().level()).isNull();
        assertThat(request.skillProfiles()).isEmpty();
        assertThat(request.skillStats()).extracting(AiCourseRecommendationRequest.SkillStatPayload::skill)
                .containsExactly("GRAMMAR", "READING");
        assertThat(request.skillStats())
                .anySatisfy(stat -> {
                    assertThat(stat.skill()).isEqualTo("GRAMMAR");
                    assertThat(stat.correctCount()).isEqualTo(1);
                    assertThat(stat.totalCount()).isEqualTo(2);
                    assertThat(stat.weakKnowledgePoints()).containsExactly("present perfect");
                });
        assertThat(request.learningHistory().recentLessonTitles()).containsExactly("Reading lesson");
        assertThat(request.learningHistory().weaknesses()).containsExactly("present perfect");
        assertThat(request.learningHistory().recentCourses()).isEmpty();
    }

    @Test
    void generateCapsHistoryWeakKnowledgePointsPerSkillToTheAiContractLimit() throws Exception {
        User student = user(1L, "Student User", UserRole.STUDENT);
        User teacher = user(2L, "Teacher User", UserRole.TEACHER);
        Course candidate = course(11L, "Grammar Course", teacher, CourseType.GRAMMAR);
        when(placementAttemptRepository.findByUserAndStatus(student, PlacementAttemptStatus.SUBMITTED))
                .thenReturn(List.of());
        when(courseEnrollmentRepository.existsByUserAndStatus(student, EnrollmentStatus.COMPLETED)).thenReturn(true);
        when(courseEnrollmentRepository.findByUserWithDetailsOrderByEnrolledAtDescIdDesc(student)).thenReturn(List.of());

        QuizAttempt attempt = quizAttempt(70L, student, "Reading lesson", Instant.parse("2026-01-02T00:00:00Z"));
        List<QuestionAnswer> answers = new ArrayList<>();
        for (int index = 0; index < 25; index++) {
            answers.add(quizAnswer(attempt, 500L + index, "Reading lesson", SkillType.GRAMMAR,
                    "weak-point-" + index, false));
        }
        when(quizAttemptRepository.findRecentByUserAndStatus(
                org.mockito.ArgumentMatchers.eq(student),
                org.mockito.ArgumentMatchers.eq(QuizAttemptStatus.SUBMITTED),
                any())).thenReturn(List.of(attempt));
        when(questionAnswerRepository.findRecentSubmittedByAttemptIdsWithQuestion(any()))
                .thenReturn(answers);
        when(courseRepository.findApprovedCourseRecommendationCandidates(ContentStatus.APPROVED))
                .thenReturn(List.of(candidate));
        when(aiLearningPathClient.generateCourseRecommendations(any(AiCourseRecommendationRequest.class)))
                .thenReturn(new AiCourseRecommendationResponse(List.of(), List.of(
                        new AiCourseRecommendationResponse.RecommendationPayload(
                                candidate.getId(), BigDecimal.ONE, "Fit"))));
        when(courseRecommendationPathRepository.findByUserAndStatusForUpdate(student, LearningPathStatus.ACTIVE))
                .thenReturn(List.of());
        when(courseRecommendationPathRepository.save(any(CourseRecommendationPath.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service().generate(student, new GenerateCourseRecommendationsRequest(8));

        ArgumentCaptor<AiCourseRecommendationRequest> requestCaptor =
                ArgumentCaptor.forClass(AiCourseRecommendationRequest.class);
        verify(aiLearningPathClient).generateCourseRecommendations(requestCaptor.capture());
        AiCourseRecommendationRequest request = requestCaptor.getValue();

        // The AI validator accepts at most 20 weak knowledge points per list. 25 distinct wrong
        // answers must not turn into a rejected request (which would surface as 503).
        assertThat(request.skillStats()).singleElement().satisfies(stat -> {
            assertThat(stat.skill()).isEqualTo("GRAMMAR");
            assertThat(stat.weakKnowledgePoints()).hasSize(20);
            assertThat(stat.weakKnowledgePoints().getFirst()).isEqualTo("weak-point-0");
            assertThat(stat.weakKnowledgePoints().getLast()).isEqualTo("weak-point-19");
        });
        assertThat(request.learningHistory().weaknesses()).hasSize(20);
    }

    @Test
    void generateCountsRepeatedSameSkillAnswersOnceForHistoryEligibility() throws Exception {
        User student = user(1L, "Student User", UserRole.STUDENT);
        when(placementAttemptRepository.findByUserAndStatus(student, PlacementAttemptStatus.SUBMITTED))
                .thenReturn(List.of());
        when(courseEnrollmentRepository.existsByUserAndStatus(student, EnrollmentStatus.COMPLETED)).thenReturn(false);
        when(questionAnswerRepository.findDistinctAnsweredSkillsByUserAndAttemptStatus(
                student, QuizAttemptStatus.SUBMITTED)).thenReturn(List.of(SkillType.GRAMMAR));

        assertThatThrownBy(() -> service().generate(student, new GenerateCourseRecommendationsRequest(8)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("learning history")
                .extracting("status")
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void generateRejectsOneSkillHistoryWithoutCompletedEnrollment() throws Exception {
        User student = user(1L, "Student User", UserRole.STUDENT);
        when(placementAttemptRepository.findByUserAndStatus(student, PlacementAttemptStatus.SUBMITTED))
                .thenReturn(List.of());
        when(courseEnrollmentRepository.existsByUserAndStatus(student, EnrollmentStatus.COMPLETED)).thenReturn(false);
        when(questionAnswerRepository.findDistinctAnsweredSkillsByUserAndAttemptStatus(
                student, QuizAttemptStatus.SUBMITTED)).thenReturn(List.of(SkillType.GRAMMAR, SkillType.SPEAKING));

        assertThatThrownBy(() -> service().generate(student, new GenerateCourseRecommendationsRequest(8)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("learning history")
                .extracting("status")
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void generateRejectsDraftOrInProgressHistoryWithoutCompletedEnrollment() throws Exception {
        User student = user(1L, "Student User", UserRole.STUDENT);
        when(placementAttemptRepository.findByUserAndStatus(student, PlacementAttemptStatus.SUBMITTED))
                .thenReturn(List.of());
        when(courseEnrollmentRepository.existsByUserAndStatus(student, EnrollmentStatus.COMPLETED)).thenReturn(false);
        when(questionAnswerRepository.findDistinctAnsweredSkillsByUserAndAttemptStatus(
                student, QuizAttemptStatus.SUBMITTED)).thenReturn(List.of());

        assertThatThrownBy(() -> service().generate(student, new GenerateCourseRecommendationsRequest(8)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("learning history");
        verify(questionAnswerRepository).findDistinctAnsweredSkillsByUserAndAttemptStatus(
                student, QuizAttemptStatus.SUBMITTED);
    }

    @Test
    void generateRejectsNoPlacementAndNoHistory() throws Exception {
        User student = user(1L, "Student User", UserRole.STUDENT);
        when(placementAttemptRepository.findByUserAndStatus(student, PlacementAttemptStatus.SUBMITTED))
                .thenReturn(List.of());
        when(courseEnrollmentRepository.existsByUserAndStatus(student, EnrollmentStatus.COMPLETED)).thenReturn(false);
        when(questionAnswerRepository.findDistinctAnsweredSkillsByUserAndAttemptStatus(
                student, QuizAttemptStatus.SUBMITTED)).thenReturn(List.of());

        assertThatThrownBy(() -> service().generate(student, new GenerateCourseRecommendationsRequest(8)))
                .isInstanceOf(ApiException.class)
                .extracting("status")
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void generateSendsNoStudentDatabaseIdEmailOrRawAnswerText() throws Exception {
        User student = user(987654L, "Secret Student", UserRole.STUDENT);
        student.setEmail("secret.student@example.com");
        User teacher = user(2L, "Teacher User", UserRole.TEACHER);
        Course candidate = course(10L, "Grammar Course", teacher, CourseType.GRAMMAR);
        PlacementAttempt attempt = versionTwoPlacementAttempt(40L, student);
        addVersionTwoCells(attempt, true, null);
        stubSuccessfulGeneration(student, attempt, candidate);

        service().generate(student, new GenerateCourseRecommendationsRequest(8));
        service().generate(student, new GenerateCourseRecommendationsRequest(8));

        ArgumentCaptor<AiCourseRecommendationRequest> requestCaptor = ArgumentCaptor.forClass(AiCourseRecommendationRequest.class);
        verify(aiLearningPathClient, times(2)).generateCourseRecommendations(requestCaptor.capture());
        String firstJson = new ObjectMapper().writeValueAsString(requestCaptor.getAllValues().get(0));
        String secondJson = new ObjectMapper().writeValueAsString(requestCaptor.getAllValues().get(1));

        assertThat(firstJson).doesNotContain("987654");
        assertThat(firstJson).doesNotContain("secret.student@example.com");
        assertThat(firstJson).doesNotContain("Secret Student");
        assertThat(firstJson).contains("correlationId");
        assertThat(requestCaptor.getAllValues().get(0).student().correlationId())
                .isNotEqualTo(requestCaptor.getAllValues().get(1).student().correlationId());
    }

    @Test
    void candidateSelectionKeepsOnlyApprovedCoursesWithApprovedNonPlacementLessons() throws Exception {
        User student = user(1L, "Student User", UserRole.STUDENT);
        User teacher = user(2L, "Teacher User", UserRole.TEACHER);
        Course eligible = course(10L, "Eligible Course", teacher, CourseType.GRAMMAR);
        Course placementOnly = course(11L, "Placement Only", teacher, CourseType.GRAMMAR);
        placementOnly.getTopics().getFirst().getLessons().getFirst().setPlacementTest(true);
        Course unapprovedLesson = course(12L, "Unapproved Lesson", teacher, CourseType.GRAMMAR);
        unapprovedLesson.getTopics().getFirst().getLessons().getFirst().setStatus(ContentStatus.DRAFT);
        when(placementAttemptRepository.findByUserAndStatus(student, PlacementAttemptStatus.SUBMITTED))
                .thenReturn(List.of(placementAttempt(40L, student)));
        when(courseRepository.findApprovedCourseRecommendationCandidates(ContentStatus.APPROVED))
                .thenReturn(List.of(placementOnly, unapprovedLesson, eligible));
        when(courseEnrollmentRepository.findByUserWithDetailsOrderByEnrolledAtDescIdDesc(student)).thenReturn(List.of());
        when(aiLearningPathClient.generateCourseRecommendations(any(AiCourseRecommendationRequest.class)))
                .thenReturn(new AiCourseRecommendationResponse(List.of(), List.of(
                        new AiCourseRecommendationResponse.RecommendationPayload(
                                eligible.getId(), BigDecimal.ONE, "Eligible"))));
        when(courseRecommendationPathRepository.findByUserAndStatusForUpdate(student, LearningPathStatus.ACTIVE))
                .thenReturn(List.of());
        when(courseRecommendationPathRepository.save(any(CourseRecommendationPath.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service().generate(student, new GenerateCourseRecommendationsRequest(8));

        ArgumentCaptor<AiCourseRecommendationRequest> requestCaptor = ArgumentCaptor.forClass(AiCourseRecommendationRequest.class);
        verify(aiLearningPathClient).generateCourseRecommendations(requestCaptor.capture());
        AiCourseRecommendationRequest request = requestCaptor.getValue();
        assertThat(request.candidateCourses())
                .extracting(AiCourseRecommendationRequest.CandidateCoursePayload::courseId)
                .containsExactly(eligible.getId());
        assertThat(request.constraints().allowedCourseIds()).containsExactly(eligible.getId());
    }

    @Test
    void candidatePayloadCarriesBoundedCoverageFromApprovedContentOnly() throws Exception {
        User student = user(1L, "Student User", UserRole.STUDENT);
        User teacher = user(2L, "Teacher User", UserRole.TEACHER);
        Course candidate = course(10L, "Grammar Course", teacher, CourseType.GRAMMAR);
        List<CourseRecommendationCoverageRow> rows = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            rows.add(coverageRow(10L, "Topic " + i, SkillType.GRAMMAR, SkillType.GRAMMAR,
                    CefrLevel.B1, "KP " + i, ContentStatus.APPROVED));
        }
        for (int i = 0; i < 25; i++) {
            rows.add(coverageRow(10L, "Topic 0", SkillType.GRAMMAR, SkillType.GRAMMAR,
                    CefrLevel.B1, "KP " + i, ContentStatus.APPROVED));
        }
        rows.add(coverageRow(10L, "Topic 0", SkillType.GRAMMAR, SkillType.GRAMMAR,
                CefrLevel.C1, "should not appear", ContentStatus.DRAFT));
        when(placementAttemptRepository.findByUserAndStatus(student, PlacementAttemptStatus.SUBMITTED))
                .thenReturn(List.of(placementAttempt(40L, student)));
        when(courseRepository.findApprovedCourseRecommendationCandidates(ContentStatus.APPROVED))
                .thenReturn(List.of(candidate));
        when(courseRepository.findApprovedRecommendationCoverage(ContentStatus.APPROVED)).thenReturn(rows);
        when(courseEnrollmentRepository.findByUserWithDetailsOrderByEnrolledAtDescIdDesc(student)).thenReturn(List.of());
        when(aiLearningPathClient.generateCourseRecommendations(any(AiCourseRecommendationRequest.class)))
                .thenReturn(new AiCourseRecommendationResponse(List.of(), List.of(
                        new AiCourseRecommendationResponse.RecommendationPayload(
                                candidate.getId(), BigDecimal.ONE, "Coverage"))));
        when(courseRecommendationPathRepository.findByUserAndStatusForUpdate(student, LearningPathStatus.ACTIVE))
                .thenReturn(List.of());
        when(courseRecommendationPathRepository.save(any(CourseRecommendationPath.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service().generate(student, new GenerateCourseRecommendationsRequest(8));

        ArgumentCaptor<AiCourseRecommendationRequest> requestCaptor = ArgumentCaptor.forClass(AiCourseRecommendationRequest.class);
        verify(aiLearningPathClient).generateCourseRecommendations(requestCaptor.capture());
        AiCourseRecommendationRequest.CandidateCoursePayload payload = requestCaptor.getValue()
                .candidateCourses().getFirst();

        assertThat(payload.skills()).containsExactly("GRAMMAR");
        assertThat(payload.skillLevels()).containsExactly(
                new AiCourseRecommendationRequest.SkillLevelPayload("GRAMMAR", "A1"),
                new AiCourseRecommendationRequest.SkillLevelPayload("GRAMMAR", "B1"));
        assertThat(payload.topics()).hasSize(10);
        assertThat(payload.topics()).containsExactly(
                "Topic 0", "Topic 1", "Topic 2", "Topic 3", "Topic 4",
                "Topic 5", "Topic 6", "Topic 7", "Topic 8", "Topic 9");
        assertThat(payload.knowledgePoints()).hasSize(20).doesNotContain("should not appear");
    }

    @Test
    void candidateSelectionCapsAtOneHundredUsingStableCourseIdTieBreak() throws Exception {
        User student = user(1L, "Student User", UserRole.STUDENT);
        User teacher = user(2L, "Teacher User", UserRole.TEACHER);
        List<Course> courses = new ArrayList<>();
        for (long id = 105L; id >= 1L; id--) {
            courses.add(course(id, "Course " + id, teacher, CourseType.GRAMMAR));
        }
        when(placementAttemptRepository.findByUserAndStatus(student, PlacementAttemptStatus.SUBMITTED))
                .thenReturn(List.of(placementAttempt(40L, student)));
        when(courseRepository.findApprovedCourseRecommendationCandidates(ContentStatus.APPROVED))
                .thenReturn(courses);
        when(courseEnrollmentRepository.findByUserWithDetailsOrderByEnrolledAtDescIdDesc(student)).thenReturn(List.of());
        when(aiLearningPathClient.generateCourseRecommendations(any(AiCourseRecommendationRequest.class)))
                .thenReturn(new AiCourseRecommendationResponse(List.of(), List.of(
                        new AiCourseRecommendationResponse.RecommendationPayload(1L, BigDecimal.ONE, "First"))));
        when(courseRecommendationPathRepository.findByUserAndStatusForUpdate(student, LearningPathStatus.ACTIVE))
                .thenReturn(List.of());
        when(courseRecommendationPathRepository.save(any(CourseRecommendationPath.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service().generate(student, new GenerateCourseRecommendationsRequest(8));

        ArgumentCaptor<AiCourseRecommendationRequest> requestCaptor = ArgumentCaptor.forClass(AiCourseRecommendationRequest.class);
        verify(aiLearningPathClient).generateCourseRecommendations(requestCaptor.capture());
        AiCourseRecommendationRequest request = requestCaptor.getValue();
        List<Long> expectedIds = new ArrayList<>();
        for (long id = 1L; id <= 100L; id++) {
            expectedIds.add(id);
        }

        assertThat(request.candidateCourses())
                .extracting(AiCourseRecommendationRequest.CandidateCoursePayload::courseId)
                .containsExactlyElementsOf(expectedIds);
        assertThat(request.constraints().allowedCourseIds()).containsExactlyElementsOf(expectedIds);
    }

    @Test
    void generateReturnsNoMatchGuidanceWithoutCallingAiOrRecordingUsageWhenNoEligibleCandidates() throws Exception {
        User student = user(1L, "Student User", UserRole.STUDENT);
        PlacementAttempt attempt = placementAttempt(40L, student);
        when(placementAttemptRepository.findByUserAndStatus(student, PlacementAttemptStatus.SUBMITTED))
                .thenReturn(List.of(attempt));
        when(courseRepository.findApprovedCourseRecommendationCandidates(ContentStatus.APPROVED))
                .thenReturn(List.of());
        when(courseEnrollmentRepository.findByUserWithDetailsOrderByEnrolledAtDescIdDesc(student)).thenReturn(List.of());

        CourseRecommendationPathResponse response = service().generate(student, new GenerateCourseRecommendationsRequest(8));

        assertThat(response.status()).isEqualTo("NO_MATCH");
        assertThat(response.id()).isNull();
        assertThat(response.generatedAt()).isNull();
        assertThat(response.source()).isNull();
        assertThat(response.items()).isEmpty();
        assertThat(response.evidenceSource()).isEqualTo("PLACEMENT");
        assertThat(response.guidance()).isNotNull();
        assertThat(response.guidance().evidenceSource()).isEqualTo("PLACEMENT");
        assertThat(response.guidance().noMatchingCourse()).isTrue();
        assertThat(response.guidance().noMatchingCourseNotice()).isNotBlank();
        assertThat(response.guidance().writingStatus()).isEqualTo("NOT_ASSESSED");
        verify(aiLearningPathClient, never()).generateCourseRecommendations(any(AiCourseRecommendationRequest.class));
        verify(aiUsageGuard, never()).recordAcceptedUsage(any(User.class), any(AiUsageFeature.class));
        verify(courseRecommendationPathRepository, never()).findByUserAndStatusForUpdate(any(User.class), any());
        verify(courseRecommendationPathRepository, never()).save(any(CourseRecommendationPath.class));
    }

    @Test
    void generateReturnsNoMatchAndPreservesActivePathWhenAiReturnsNoRecommendations() throws Exception {
        User student = user(1L, "Student User", UserRole.STUDENT);
        User teacher = user(2L, "Teacher User", UserRole.TEACHER);
        Course course = course(10L, "Grammar Course", teacher, CourseType.GRAMMAR);
        CourseRecommendationPath existingPath = recommendationPath(30L, student);
        when(placementAttemptRepository.findByUserAndStatus(student, PlacementAttemptStatus.SUBMITTED))
                .thenReturn(List.of(placementAttempt(40L, student)));
        when(courseRepository.findApprovedCourseRecommendationCandidates(ContentStatus.APPROVED)).thenReturn(List.of(course));
        when(courseEnrollmentRepository.findByUserWithDetailsOrderByEnrolledAtDescIdDesc(student)).thenReturn(List.of());
        when(aiLearningPathClient.generateCourseRecommendations(any(AiCourseRecommendationRequest.class)))
                .thenReturn(new AiCourseRecommendationResponse(List.of(), List.of()));

        CourseRecommendationPathResponse response = service().generate(student, new GenerateCourseRecommendationsRequest(8));

        assertThat(response.status()).isEqualTo("NO_MATCH");
        assertThat(response.items()).isEmpty();
        assertThat(response.guidance()).isNotNull();
        assertThat(response.guidance().noMatchingCourse()).isTrue();
        assertThat(existingPath.getStatus()).isEqualTo(LearningPathStatus.ACTIVE);
        verify(aiUsageGuard).recordAcceptedUsage(student, AiUsageFeature.COURSE_RECOMMENDATION);
        verify(courseRecommendationPathRepository, never()).findByUserAndStatusForUpdate(any(User.class), any());
        verify(courseRecommendationPathRepository, never()).save(any(CourseRecommendationPath.class));
        verify(courseRecommendationItemRepository, never()).saveAll(any());
    }

    @Test
    void generateReturnsNoMatchWhenEveryCandidateLosesEligibilityBeforePersistence() throws Exception {
        User student = user(1L, "Student User", UserRole.STUDENT);
        User teacher = user(2L, "Teacher User", UserRole.TEACHER);
        Course course = course(10L, "Grammar Course", teacher, CourseType.GRAMMAR);
        CourseRecommendationPath existingPath = recommendationPath(30L, student);
        when(placementAttemptRepository.findByUserAndStatus(student, PlacementAttemptStatus.SUBMITTED))
                .thenReturn(List.of(placementAttempt(40L, student)));
        when(courseRepository.findApprovedCourseRecommendationCandidates(ContentStatus.APPROVED))
                .thenReturn(List.of(course), List.of());
        when(courseEnrollmentRepository.findByUserWithDetailsOrderByEnrolledAtDescIdDesc(student)).thenReturn(List.of());
        when(aiLearningPathClient.generateCourseRecommendations(any(AiCourseRecommendationRequest.class)))
                .thenReturn(new AiCourseRecommendationResponse(List.of(), List.of(
                        new AiCourseRecommendationResponse.RecommendationPayload(
                                course.getId(), BigDecimal.ONE, "Fit"))));

        CourseRecommendationPathResponse response = service().generate(student, new GenerateCourseRecommendationsRequest(8));

        assertThat(response.status()).isEqualTo("NO_MATCH");
        assertThat(response.items()).isEmpty();
        assertThat(existingPath.getStatus()).isEqualTo(LearningPathStatus.ACTIVE);
        verify(courseRecommendationPathRepository, never()).findByUserAndStatusForUpdate(any(User.class), any());
        verify(courseRecommendationPathRepository, never()).save(any(CourseRecommendationPath.class));
    }

    @Test
    void generateDropsStaleCandidatesAndPersistsOnlyStillEligibleMatches() throws Exception {
        User student = user(1L, "Student User", UserRole.STUDENT);
        User teacher = user(2L, "Teacher User", UserRole.TEACHER);
        Course staleCourse = course(10L, "Stale Course", teacher, CourseType.GRAMMAR);
        Course eligibleCourse = course(11L, "Eligible Course", teacher, CourseType.VOCABULARY);
        when(placementAttemptRepository.findByUserAndStatus(student, PlacementAttemptStatus.SUBMITTED))
                .thenReturn(List.of(placementAttempt(40L, student)));
        when(courseRepository.findApprovedCourseRecommendationCandidates(ContentStatus.APPROVED))
                .thenReturn(List.of(staleCourse, eligibleCourse), List.of(eligibleCourse));
        when(courseEnrollmentRepository.findByUserWithDetailsOrderByEnrolledAtDescIdDesc(student)).thenReturn(List.of());
        when(aiLearningPathClient.generateCourseRecommendations(any(AiCourseRecommendationRequest.class)))
                .thenReturn(new AiCourseRecommendationResponse(List.of(), List.of(
                        new AiCourseRecommendationResponse.RecommendationPayload(
                                staleCourse.getId(), BigDecimal.ONE, "Stale fit"),
                        new AiCourseRecommendationResponse.RecommendationPayload(
                                eligibleCourse.getId(), BigDecimal.ONE, "Eligible fit"))));
        when(courseRecommendationPathRepository.findByUserAndStatusForUpdate(student, LearningPathStatus.ACTIVE))
                .thenReturn(List.of());
        when(courseRecommendationPathRepository.save(any(CourseRecommendationPath.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        CourseRecommendationPathResponse response = service().generate(student, new GenerateCourseRecommendationsRequest(8));

        assertThat(response.status()).isEqualTo("ACTIVE");
        assertThat(response.items()).hasSize(1);
        assertThat(response.items().getFirst().courseId()).isEqualTo(eligibleCourse.getId());
    }

    @Test
    void generateReturnsServiceUnavailableAndKeepsActivePathWhenAiClientFails() throws Exception {
        User student = user(1L, "Student User", UserRole.STUDENT);
        User teacher = user(2L, "Teacher User", UserRole.TEACHER);
        Course course = course(10L, "Grammar Course", teacher, CourseType.GRAMMAR);
        CourseRecommendationPath existingPath = recommendationPath(30L, student);
        when(placementAttemptRepository.findByUserAndStatus(student, PlacementAttemptStatus.SUBMITTED))
                .thenReturn(List.of(placementAttempt(40L, student)));
        when(courseRepository.findApprovedCourseRecommendationCandidates(ContentStatus.APPROVED)).thenReturn(List.of(course));
        when(courseEnrollmentRepository.findByUserWithDetailsOrderByEnrolledAtDescIdDesc(student)).thenReturn(List.of());
        when(aiLearningPathClient.generateCourseRecommendations(any(AiCourseRecommendationRequest.class)))
                .thenThrow(new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "AI service is unavailable."));

        assertThatThrownBy(() -> service().generate(student, new GenerateCourseRecommendationsRequest(8)))
                .isInstanceOf(ApiException.class)
                .extracting("status")
                .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);

        assertThat(existingPath.getStatus()).isEqualTo(LearningPathStatus.ACTIVE);
        verify(courseRecommendationPathRepository, never()).save(any(CourseRecommendationPath.class));
    }

    @Test
    void generateTreatsMalformedAiResponseAsServiceUnavailableInsteadOfNoMatch() throws Exception {
        User student = user(1L, "Student User", UserRole.STUDENT);
        User teacher = user(2L, "Teacher User", UserRole.TEACHER);
        Course course = course(10L, "Grammar Course", teacher, CourseType.GRAMMAR);
        when(placementAttemptRepository.findByUserAndStatus(student, PlacementAttemptStatus.SUBMITTED))
                .thenReturn(List.of(placementAttempt(40L, student)));
        when(courseRepository.findApprovedCourseRecommendationCandidates(ContentStatus.APPROVED)).thenReturn(List.of(course));
        when(courseEnrollmentRepository.findByUserWithDetailsOrderByEnrolledAtDescIdDesc(student)).thenReturn(List.of());
        when(aiLearningPathClient.generateCourseRecommendations(any(AiCourseRecommendationRequest.class)))
                .thenReturn(null);

        assertThatThrownBy(() -> service().generate(student, new GenerateCourseRecommendationsRequest(8)))
                .isInstanceOf(ApiException.class)
                .extracting("status")
                .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        verify(courseRecommendationPathRepository, never()).save(any(CourseRecommendationPath.class));
    }

    @Test
    void generateTreatsNullRecommendationListAsServiceUnavailable() throws Exception {
        User student = user(1L, "Student User", UserRole.STUDENT);
        User teacher = user(2L, "Teacher User", UserRole.TEACHER);
        Course course = course(10L, "Grammar Course", teacher, CourseType.GRAMMAR);
        when(placementAttemptRepository.findByUserAndStatus(student, PlacementAttemptStatus.SUBMITTED))
                .thenReturn(List.of(placementAttempt(40L, student)));
        when(courseRepository.findApprovedCourseRecommendationCandidates(ContentStatus.APPROVED)).thenReturn(List.of(course));
        when(courseEnrollmentRepository.findByUserWithDetailsOrderByEnrolledAtDescIdDesc(student)).thenReturn(List.of());
        when(aiLearningPathClient.generateCourseRecommendations(any(AiCourseRecommendationRequest.class)))
                .thenReturn(new AiCourseRecommendationResponse(List.of(), null));

        assertThatThrownBy(() -> service().generate(student, new GenerateCourseRecommendationsRequest(8)))
                .isInstanceOf(ApiException.class)
                .extracting("status")
                .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Test
    void generateExcludesLegacyWritingEvidenceFromSkillStatsAndGuidance() throws Exception {
        User student = user(1L, "Student User", UserRole.STUDENT);
        User teacher = user(2L, "Teacher User", UserRole.TEACHER);
        Course course = course(10L, "Grammar Course", teacher, CourseType.GRAMMAR);
        PlacementAttempt attempt = placementAttempt(40L, student);
        addPlacementAnswer(attempt, 100L, "GRAMMAR", "articles", true, 100);
        addPlacementAnswer(attempt, 101L, "WRITING", "essay structure", false, 0);
        when(placementAttemptRepository.findByUserAndStatus(student, PlacementAttemptStatus.SUBMITTED))
                .thenReturn(List.of(attempt));
        when(courseRepository.findApprovedCourseRecommendationCandidates(ContentStatus.APPROVED)).thenReturn(List.of(course));
        when(courseEnrollmentRepository.findByUserWithDetailsOrderByEnrolledAtDescIdDesc(student)).thenReturn(List.of());
        when(aiLearningPathClient.generateCourseRecommendations(any(AiCourseRecommendationRequest.class)))
                .thenReturn(new AiCourseRecommendationResponse(List.of(), List.of(
                        new AiCourseRecommendationResponse.RecommendationPayload(course.getId(), BigDecimal.ONE, "Fit"))));
        when(courseRecommendationPathRepository.findByUserAndStatusForUpdate(student, LearningPathStatus.ACTIVE))
                .thenReturn(List.of());
        when(courseRecommendationPathRepository.save(any(CourseRecommendationPath.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        CourseRecommendationPathResponse response = service().generate(student, new GenerateCourseRecommendationsRequest(8));

        ArgumentCaptor<AiCourseRecommendationRequest> requestCaptor =
                ArgumentCaptor.forClass(AiCourseRecommendationRequest.class);
        verify(aiLearningPathClient).generateCourseRecommendations(requestCaptor.capture());
        assertThat(requestCaptor.getValue().skillStats())
                .extracting(AiCourseRecommendationRequest.SkillStatPayload::skill)
                .containsExactly("GRAMMAR");
        assertThat(response.guidance().writingStatus()).isEqualTo("NOT_ASSESSED");
        assertThat(response.guidance().strengths())
                .allSatisfy(strength -> assertThat(strength).doesNotContainIgnoringCase("Writing"));
        assertThat(response.guidance().improvementAreas())
                .allSatisfy(area -> assertThat(area)
                        .doesNotContainIgnoringCase("Writing")
                        .doesNotContain("essay structure"));
    }

    @Test
    void generateIncludesEvidenceBasedGuidanceOnMatchedResponse() throws Exception {
        User student = user(1L, "Student User", UserRole.STUDENT);
        User teacher = user(2L, "Teacher User", UserRole.TEACHER);
        Course course = course(10L, "Grammar Course", teacher, CourseType.GRAMMAR);
        PlacementAttempt attempt = versionTwoPlacementAttempt(40L, student);
        addVersionTwoCells(attempt, true, null);
        stubSuccessfulGeneration(student, attempt, course);

        CourseRecommendationPathResponse response = service().generate(student, new GenerateCourseRecommendationsRequest(8));

        assertThat(response.status()).isEqualTo("ACTIVE");
        assertThat(response.evidenceSource()).isEqualTo("PLACEMENT");
        assertThat(response.guidance()).isNotNull();
        assertThat(response.guidance().evidenceSource()).isEqualTo("PLACEMENT");
        assertThat(response.guidance().noMatchingCourse()).isFalse();
        assertThat(response.guidance().noMatchingCourseNotice()).isNull();
        assertThat(response.guidance().writingStatus()).isEqualTo("NOT_ASSESSED");
        assertThat(response.guidance().strengths()).isNotEmpty();
        assertThat(response.guidance().strengths()).allSatisfy(strength ->
                assertThat(strength).doesNotContainIgnoringCase("weak"));
        assertThat(String.join(" ", response.guidance().uncertaintyNotes()))
                .containsIgnoringCase("Writing")
                .containsIgnoringCase("not assessed");
    }

    @Test
    void generateGuidanceDoesNotReportSkippedPlacementItemsAsWeaknesses() throws Exception {
        User student = user(1L, "Student User", UserRole.STUDENT);
        PlacementAttempt attempt = versionTwoPlacementAttempt(40L, student);
        addVersionTwoCells(attempt, false, null);
        when(placementAttemptRepository.findByUserAndStatus(student, PlacementAttemptStatus.SUBMITTED))
                .thenReturn(List.of(attempt));
        when(courseRepository.findApprovedCourseRecommendationCandidates(ContentStatus.APPROVED)).thenReturn(List.of());
        when(courseEnrollmentRepository.findByUserWithDetailsOrderByEnrolledAtDescIdDesc(student)).thenReturn(List.of());

        CourseRecommendationPathResponse response = service().generate(student, new GenerateCourseRecommendationsRequest(8));

        assertThat(response.status()).isEqualTo("NO_MATCH");
        assertThat(response.guidance().strengths()).isEmpty();
        assertThat(response.guidance().improvementAreas()).isEmpty();
        assertThat(String.join(" ", response.guidance().uncertaintyNotes()))
                .containsIgnoringCase("not assessed")
                .containsIgnoringCase("no items were answered");
    }

    @Test
    void generateHistoryGuidanceIdentifiesHistorySourceAndDoesNotInventPlacementBands() throws Exception {
        User student = user(1L, "Student User", UserRole.STUDENT);
        User teacher = user(2L, "Teacher User", UserRole.TEACHER);
        Course candidate = course(11L, "Grammar Course", teacher, CourseType.GRAMMAR);
        when(placementAttemptRepository.findByUserAndStatus(student, PlacementAttemptStatus.SUBMITTED))
                .thenReturn(List.of());
        when(courseEnrollmentRepository.existsByUserAndStatus(student, EnrollmentStatus.COMPLETED)).thenReturn(false);
        when(courseEnrollmentRepository.findByUserWithDetailsOrderByEnrolledAtDescIdDesc(student)).thenReturn(List.of());
        when(questionAnswerRepository.findDistinctAnsweredSkillsByUserAndAttemptStatus(
                student, QuizAttemptStatus.SUBMITTED)).thenReturn(List.of(SkillType.GRAMMAR, SkillType.READING));

        QuizAttempt attempt = quizAttempt(70L, student, "Reading lesson", Instant.parse("2026-01-02T00:00:00Z"));
        QuestionAnswer grammarCorrect = quizAnswer(attempt, 200L, "Reading lesson", SkillType.GRAMMAR, "articles", true);
        QuestionAnswer grammarWrong = quizAnswer(attempt, 201L, "Reading lesson", SkillType.GRAMMAR, "present perfect", false);
        QuestionAnswer readingCorrect = quizAnswer(attempt, 202L, "Reading lesson", SkillType.READING, "scanning", true);
        when(quizAttemptRepository.findRecentByUserAndStatus(
                org.mockito.ArgumentMatchers.eq(student),
                org.mockito.ArgumentMatchers.eq(QuizAttemptStatus.SUBMITTED),
                any())).thenReturn(List.of(attempt));
        when(questionAnswerRepository.findRecentSubmittedByAttemptIdsWithQuestion(any()))
                .thenReturn(List.of(grammarCorrect, grammarWrong, readingCorrect));
        when(courseRepository.findApprovedCourseRecommendationCandidates(ContentStatus.APPROVED)).thenReturn(List.of(candidate));
        when(aiLearningPathClient.generateCourseRecommendations(any(AiCourseRecommendationRequest.class)))
                .thenReturn(new AiCourseRecommendationResponse(List.of(), List.of(
                        new AiCourseRecommendationResponse.RecommendationPayload(candidate.getId(), BigDecimal.ONE, "Fit"))));
        when(courseRecommendationPathRepository.findByUserAndStatusForUpdate(student, LearningPathStatus.ACTIVE)).thenReturn(List.of());
        when(courseRecommendationPathRepository.save(any(CourseRecommendationPath.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        CourseRecommendationPathResponse response = service().generate(student, new GenerateCourseRecommendationsRequest(8));

        assertThat(response.evidenceSource()).isEqualTo("LEARNING_HISTORY");
        assertThat(response.guidance()).isNotNull();
        assertThat(response.guidance().evidenceSource()).isEqualTo("LEARNING_HISTORY");
        assertThat(String.join(" ", response.guidance().uncertaintyNotes()))
                .containsIgnoringCase("learning history");
        assertThat(response.guidance().uncertaintyNotes())
                .noneSatisfy(note -> assertThat(note).containsIgnoringCase("indicative"));
        assertThat(response.guidance().improvementAreas())
                .anySatisfy(area -> assertThat(area).contains("present perfect"));
        assertThat(response.guidance().improvementAreas())
                .allSatisfy(area -> assertThat(area).doesNotContainIgnoringCase("Vocabulary"));
    }

    private CourseRecommendationCoverageRow coverageRow(Long courseId, String topicName, SkillType lessonSkill,
            SkillType questionSkill, CefrLevel questionLevel, String knowledgePoint, ContentStatus questionStatus) {
        return new CourseRecommendationCoverageRow() {
            @Override
            public Long getCourseId() {
                return courseId;
            }

            @Override
            public String getCourseName() {
                return "Course " + courseId;
            }

            @Override
            public String getCourseDescription() {
                return "Course " + courseId + " description";
            }

            @Override
            public CourseType getCourseType() {
                return CourseType.GRAMMAR;
            }

            @Override
            public String getCourseLevel() {
                return "A1";
            }

            @Override
            public String getTeacherName() {
                return "Teacher User";
            }

            @Override
            public String getTopicName() {
                return topicName;
            }

            @Override
            public SkillType getLessonSkill() {
                return lessonSkill;
            }

            @Override
            public SkillType getQuestionSkill() {
                return questionSkill;
            }

            @Override
            public CefrLevel getQuestionCefrLevel() {
                return questionLevel;
            }

            @Override
            public String getKnowledgePoint() {
                return knowledgePoint;
            }

            @Override
            public ContentStatus getQuestionStatus() {
                return questionStatus;
            }
        };
    }

    private void stubSuccessfulGeneration(User student, PlacementAttempt attempt, Course candidate) {
        when(placementAttemptRepository.findByUserAndStatus(student, PlacementAttemptStatus.SUBMITTED))
                .thenReturn(List.of(attempt));
        when(courseRepository.findApprovedCourseRecommendationCandidates(ContentStatus.APPROVED)).thenReturn(List.of(candidate));
        when(courseEnrollmentRepository.findByUserWithDetailsOrderByEnrolledAtDescIdDesc(student)).thenReturn(List.of());
        when(aiLearningPathClient.generateCourseRecommendations(any(AiCourseRecommendationRequest.class)))
                .thenReturn(new AiCourseRecommendationResponse(List.of(), List.of(
                        new AiCourseRecommendationResponse.RecommendationPayload(candidate.getId(), BigDecimal.ONE, "Fit"))));
        when(courseRecommendationPathRepository.findByUserAndStatusForUpdate(student, LearningPathStatus.ACTIVE)).thenReturn(List.of());
        when(courseRecommendationPathRepository.save(any(CourseRecommendationPath.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private StudentCourseRecommendationService service() {
        return new StudentCourseRecommendationService(
                courseRepository,
                courseEnrollmentRepository,
                courseRecommendationPathRepository,
                courseRecommendationItemRepository,
                aiLearningPathClient,
                aiUsageGuard,
                new ObjectMapper(),
                null,
                new RecommendationEvidenceBuilder(
                        placementAttemptRepository,
                        courseEnrollmentRepository,
                        questionAnswerRepository,
                        quizAttemptRepository),
                new RecommendationGuidanceBuilder());
    }

    private User user(Long id, String fullName, UserRole role) throws Exception {
        User user = new User();
        setField(user, "id", id);
        user.setEmail(fullName.toLowerCase().replace(' ', '.') + "@example.com");
        user.setFullName(fullName);
        user.setRole(role);
        return user;
    }

    private Course course(Long id, String name, User teacher, CourseType type) throws Exception {
        Course course = new Course();
        setField(course, "id", id);
        course.setName(name);
        course.setDescription(name + " description");
        course.setTeacher(teacher);
        course.setType(type);
        course.setLevel("A1");
        course.setStatus(ContentStatus.APPROVED);
        Topic topic = new Topic();
        topic.setCourse(course);
        course.getTopics().add(topic);
        Lesson lesson = new Lesson();
        lesson.setTopic(topic);
        lesson.setTeacher(teacher);
        lesson.setTitle(name + " lesson");
        lesson.setSkillType(SkillType.GRAMMAR);
        lesson.setPlacementTest(false);
        lesson.setStatus(ContentStatus.APPROVED);
        topic.getLessons().add(lesson);
        return course;
    }

    private CourseEnrollment enrollment(Long id, User student, Course course, EnrollmentStatus status) throws Exception {
        CourseEnrollment enrollment = new CourseEnrollment();
        setField(enrollment, "id", id);
        enrollment.setUser(student);
        enrollment.setCourse(course);
        enrollment.setStatus(status);
        return enrollment;
    }

    private PlacementAttempt placementAttempt(Long id, User student) throws Exception {
        PlacementAttempt attempt = new PlacementAttempt();
        setField(attempt, "id", id);
        attempt.setUser(student);
        attempt.setStatus(PlacementAttemptStatus.SUBMITTED);
        attempt.setStartedAt(Instant.parse("2026-01-01T00:00:00Z"));
        attempt.setSubmittedAt(Instant.parse("2026-01-01T00:10:00Z"));
        attempt.setExpiresAt(Instant.parse("2026-01-01T00:20:00Z"));
        attempt.setScorePercent(80);
        return attempt;
    }

    private PlacementAttempt versionTwoPlacementAttempt(Long id, User student) throws Exception {
        PlacementAttempt attempt = placementAttempt(id, student);
        attempt.setFormatVersion(PlacementAttempt.FORMAT_VERSION_SKILL_LEVEL);
        return attempt;
    }

    private void addPlacementAnswer(PlacementAttempt attempt, Long questionId, String skill, String knowledgePoint,
            boolean correct, int scorePercent) throws Exception {
        Question question = new Question();
        setField(question, "id", questionId);
        question.setType(QuestionType.MULTIPLE_CHOICE);
        question.setQuestionText("Question " + questionId);
        question.setKnowledgePoint(knowledgePoint);
        PlacementAttemptQuestion attemptQuestion = new PlacementAttemptQuestion();
        attemptQuestion.setPlacementAttempt(attempt);
        attemptQuestion.setQuestion(question);
        attemptQuestion.setSkill(skill);
        attemptQuestion.setSequenceOrder(attempt.getQuestions().size() + 1);
        attempt.getQuestions().add(attemptQuestion);
        PlacementAttemptAnswer answer = new PlacementAttemptAnswer();
        answer.setPlacementAttempt(attempt);
        answer.setQuestion(question);
        answer.setAnswerText("chosen answer");
        answer.setCorrect(correct);
        answer.setScorePercent(scorePercent);
        attempt.getAnswers().add(answer);
    }

    private void addVersionTwoCells(PlacementAttempt attempt, boolean answeredCorrectly, String wrongKnowledgePoint)
            throws Exception {
        long questionId = 1000L;
        for (SkillType skill : List.of(SkillType.VOCABULARY, SkillType.GRAMMAR, SkillType.READING, SkillType.LISTENING)) {
            for (CefrLevel level : CefrLevel.values()) {
                for (int item = 0; item < 3; item++) {
                    Question question = new Question();
                    setField(question, "id", questionId);
                    question.setType(QuestionType.MULTIPLE_CHOICE);
                    question.setQuestionText("Question " + questionId);
                    question.setKnowledgePoint(skill.name().toLowerCase() + "-" + level.name() + "-" + item);
                    PlacementAttemptQuestion attemptQuestion = new PlacementAttemptQuestion();
                    attemptQuestion.setPlacementAttempt(attempt);
                    attemptQuestion.setQuestion(question);
                    attemptQuestion.setSkill(skill.name());
                    attemptQuestion.setCefrLevel(level);
                    attemptQuestion.setQuestionType(QuestionType.MULTIPLE_CHOICE);
                    attemptQuestion.setSequenceOrder(attempt.getQuestions().size() + 1);
                    attemptQuestion.setKnowledgePoint(skill.name().toLowerCase() + "-" + level.name() + "-" + item);
                    attempt.getQuestions().add(attemptQuestion);

                    PlacementAttemptAnswer answer = new PlacementAttemptAnswer();
                    answer.setPlacementAttempt(attempt);
                    answer.setQuestion(question);
                    answer.setCorrect(answeredCorrectly);
                    answer.setScorePercent(answeredCorrectly ? 100 : 0);
                    if (answeredCorrectly) {
                        answer.setSelectedOptionIdsJson("{\"snapshotOptionId\":" + questionId + "}");
                    } else if (wrongKnowledgePoint != null && attempt.getAnswers().isEmpty()) {
                        answer.setAnswerText("wrong answer");
                        answer.setSelectedOptionIdsJson("{\"snapshotOptionId\":" + questionId + "}");
                        attemptQuestion.setKnowledgePoint(wrongKnowledgePoint);
                    }
                    attempt.getAnswers().add(answer);
                    questionId++;
                }
            }
        }
    }

    private QuizAttempt quizAttempt(Long id, User student, String lessonTitle, Instant submittedAt) throws Exception {
        User teacher = user(2L, "Teacher User", UserRole.TEACHER);
        QuizAttempt attempt = new QuizAttempt();
        setField(attempt, "id", id);
        attempt.setUser(student);
        attempt.setStatus(QuizAttemptStatus.SUBMITTED);
        attempt.setSubmittedAt(submittedAt);
        Lesson lesson = new Lesson();
        lesson.setTeacher(teacher);
        lesson.setTitle(lessonTitle);
        lesson.setSkillType(SkillType.READING);
        attempt.setLesson(lesson);
        return attempt;
    }

    private QuestionAnswer quizAnswer(QuizAttempt attempt, Long questionId, String lessonTitle, SkillType skill,
            String knowledgePoint, boolean correct) throws Exception {
        Lesson lesson = new Lesson();
        lesson.setTitle(lessonTitle);
        lesson.setSkillType(skill);
        Question question = new Question();
        setField(question, "id", questionId);
        question.setQuestionText("Question " + questionId);
        question.setKnowledgePoint(knowledgePoint);
        question.setSkillType(skill);
        question.setLesson(lesson);

        QuestionAnswer answer = new QuestionAnswer();
        answer.setQuizAttempt(attempt);
        answer.setQuestion(question);
        answer.setAnswerText("persisted answer");
        answer.setCorrect(correct);
        answer.setScorePercent(correct ? 100 : 0);
        answer.setGradingMethod(GradingMethod.EXACT_MATCH);
        answer.setAnswerEventOrder(questionId);
        return answer;
    }

    private CourseRecommendationPath recommendationPath(Long id, User student) throws Exception {
        CourseRecommendationPath path = new CourseRecommendationPath();
        setField(path, "id", id);
        path.setUser(student);
        path.setStatus(LearningPathStatus.ACTIVE);
        path.setSource(LearningPathSource.AI_SERVICE);
        path.setGeneratedAt(Instant.parse("2026-01-01T00:00:00Z"));
        path.setWeaknessesJson("[]");
        return path;
    }

    private void setField(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
