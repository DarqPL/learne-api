package com.learne.backend.student.learning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.learne.backend.domain.auth.User;
import com.learne.backend.domain.auth.UserRepository;
import com.learne.backend.domain.auth.UserRole;
import com.learne.backend.monetization.entity.AiUsageEvent;
import com.learne.backend.monetization.enums.AiUsageFeature;
import com.learne.backend.monetization.repository.AiUsageEventRepository;
import com.learne.backend.shared.api.ApiException;
import com.learne.backend.testsupport.TestDatabaseCleaner;
import com.learne.backend.student.learning.ai.AiCourseRecommendationRequest;
import com.learne.backend.student.learning.ai.AiCourseRecommendationResponse;
import com.learne.backend.student.learning.ai.AiLearningPathClient;
import com.learne.backend.student.learning.entity.CourseEnrollment;
import com.learne.backend.student.learning.entity.PlacementAttempt;
import com.learne.backend.student.learning.entity.PlacementAttemptAnswer;
import com.learne.backend.student.learning.entity.PlacementAttemptQuestion;
import com.learne.backend.student.learning.entity.CourseRecommendationPath;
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
import com.learne.backend.student.learning.repository.CourseRecommendationPathRepository;
import com.learne.backend.student.learning.repository.PlacementAttemptAnswerRepository;
import com.learne.backend.student.learning.repository.PlacementAttemptQuestionRepository;
import com.learne.backend.student.learning.repository.PlacementAttemptRepository;
import com.learne.backend.student.learning.repository.QuestionAnswerRepository;
import com.learne.backend.student.learning.repository.QuizAttemptRepository;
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
import com.learne.backend.teacher.content.repository.CourseRepository;
import com.learne.backend.teacher.content.repository.LessonRepository;
import com.learne.backend.teacher.content.repository.QuestionOptionRepository;
import com.learne.backend.teacher.content.repository.QuestionRepository;
import com.learne.backend.teacher.content.repository.TopicRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@ActiveProfiles("test")
@AutoConfigureMockMvc
@SpringBootTest
class StudentCourseRecommendationApiTests {
    @Autowired private UserRepository userRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private TopicRepository topicRepository;
    @Autowired private LessonRepository lessonRepository;
    @Autowired private QuestionRepository questionRepository;
    @Autowired private QuestionOptionRepository questionOptionRepository;
    @Autowired private PlacementAttemptRepository placementAttemptRepository;
    @Autowired private PlacementAttemptQuestionRepository placementAttemptQuestionRepository;
    @Autowired private PlacementAttemptAnswerRepository placementAttemptAnswerRepository;
    @Autowired private CourseEnrollmentRepository courseEnrollmentRepository;
    @Autowired private QuizAttemptRepository quizAttemptRepository;
    @Autowired private QuestionAnswerRepository questionAnswerRepository;
    @Autowired private CourseRecommendationPathRepository courseRecommendationPathRepository;
    @Autowired private CourseRecommendationItemRepository courseRecommendationItemRepository;
    @Autowired private AiUsageEventRepository aiUsageEventRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private MockMvc mockMvc;

    @MockitoBean private AiLearningPathClient aiLearningPathClient;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        TestDatabaseCleaner.clean(jdbcTemplate);
    }

    @Test
    void generateCourseRecommendationsReturnsMultipleCoursesFromAi() throws Exception {
        CourseRecommendationScenario scenario = createSubmittedPlacementAndApprovedCoursesScenario();
        mockAiCourseRecommendations(List.of(
                recommendation(scenario.grammarCourseId(), "Grammar fit"),
                recommendation(scenario.vocabularyCourseId(), "Vocabulary fit")));

        mockMvc.perform(post("/api/student/course-recommendations/generate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + scenario.studentToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxItems\":8}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.evidenceSource").value("PLACEMENT"))
                .andExpect(jsonPath("$.guidance.evidenceSource").value("PLACEMENT"))
                .andExpect(jsonPath("$.guidance.noMatchingCourse").value(false))
                .andExpect(jsonPath("$.guidance.writingStatus").value("NOT_ASSESSED"))
                .andExpect(jsonPath("$.guidance.uncertaintyNotes").isArray())
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[0].courseId").value(scenario.grammarCourseId()))
                .andExpect(jsonPath("$.items[0].reason").value("Grammar fit"));
    }

    @Test
    void generateCourseRecommendationsRejectsWhenNoPlacementOrEnoughHistory() throws Exception {
        StudentScenario scenario = createStudentScenario();

        mockMvc.perform(post("/api/student/course-recommendations/generate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + scenario.studentToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxItems\":8}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void generateCourseRecommendationsTwiceLeavesOneActivePathAndArchivesPrevious() throws Exception {
        CourseRecommendationScenario scenario = createSubmittedPlacementAndApprovedCoursesScenario();
        mockAiCourseRecommendations(List.of(recommendation(scenario.grammarCourseId(), "Grammar fit")));

        mockMvc.perform(post("/api/student/course-recommendations/generate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + scenario.studentToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxItems\":8}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/student/course-recommendations/generate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + scenario.studentToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxItems\":8}"))
                .andExpect(status().isOk());

        assertThat(courseRecommendationPathRepository.findByUserAndStatus(scenario.student(), LearningPathStatus.ACTIVE))
                .hasSize(1);
        assertThat(courseRecommendationPathRepository.findByUserAndStatus(scenario.student(), LearningPathStatus.ARCHIVED))
                .hasSize(1);
    }

    @Test
    void generateCourseRecommendationsUsesCompletedEnrollmentHistoryWithoutPlacement() throws Exception {
        User teacher = saveUser("teacher@example.com", UserRole.TEACHER);
        StudentScenario scenario = createStudentScenario();
        long completedCourseId = createApprovedCourse(teacher, "Completed Course", CourseType.READING, false);
        long candidateCourseId = createApprovedCourse(teacher, "Candidate Course", CourseType.GRAMMAR, false);
        createEnrollment(scenario.student(), completedCourseId, EnrollmentStatus.COMPLETED);
        mockAiCourseRecommendations(List.of(recommendation(candidateCourseId, "History fit")));

        mockMvc.perform(post("/api/student/course-recommendations/generate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + scenario.studentToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxItems\":8}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.evidenceSource").value("LEARNING_HISTORY"))
                .andExpect(jsonPath("$.guidance.evidenceSource").value("LEARNING_HISTORY"))
                .andExpect(jsonPath("$.guidance.writingStatus").value("NOT_ASSESSED"))
                .andExpect(jsonPath("$.items", hasSize(1)));

        ArgumentCaptor<AiCourseRecommendationRequest> requestCaptor =
                ArgumentCaptor.forClass(AiCourseRecommendationRequest.class);
        verify(aiLearningPathClient).generateCourseRecommendations(requestCaptor.capture());
        AiCourseRecommendationRequest request = requestCaptor.getValue();
        assertThat(request.evidenceSource()).isEqualTo("LEARNING_HISTORY");
        assertThat(request.assessmentSummary()).isNull();
        assertThat(request.student().level()).isNull();
        assertThat(request.student().correlationId()).isNotBlank();
        assertThat(request.skillProfiles()).isEmpty();
        assertThat(request.writingStatus()).isEqualTo("NOT_ASSESSED");
    }

    @Test
    void generateCourseRecommendationsUsesTwoDistinctQuizSkillHistoryWithoutPlacement() throws Exception {
        User teacher = saveUser("teacher@example.com", UserRole.TEACHER);
        StudentScenario scenario = createStudentScenario();
        long candidateCourseId = createApprovedCourse(teacher, "Candidate Course", CourseType.GRAMMAR, false);
        createSubmittedQuizHistory(scenario.student(), teacher, "Grammar History", CourseType.GRAMMAR,
                SkillType.GRAMMAR, "present perfect", false, Instant.parse("2026-01-02T00:00:00Z"));
        createSubmittedQuizHistory(scenario.student(), teacher, "Reading History", CourseType.READING,
                SkillType.READING, "scanning", true, Instant.parse("2026-01-03T00:00:00Z"));
        mockAiCourseRecommendations(List.of(recommendation(candidateCourseId, "History fit")));

        mockMvc.perform(post("/api/student/course-recommendations/generate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + scenario.studentToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxItems\":8}"))
                .andExpect(status().isOk());

        ArgumentCaptor<AiCourseRecommendationRequest> requestCaptor =
                ArgumentCaptor.forClass(AiCourseRecommendationRequest.class);
        verify(aiLearningPathClient).generateCourseRecommendations(requestCaptor.capture());
        AiCourseRecommendationRequest request = requestCaptor.getValue();
        assertThat(request.evidenceSource()).isEqualTo("LEARNING_HISTORY");
        assertThat(request.assessmentSummary()).isNull();
        assertThat(request.skillStats()).extracting(AiCourseRecommendationRequest.SkillStatPayload::skill)
                .containsExactlyInAnyOrder("GRAMMAR", "READING");
        assertThat(request.skillStats())
                .anySatisfy(stat -> {
                    assertThat(stat.skill()).isEqualTo("GRAMMAR");
                    assertThat(stat.weakKnowledgePoints()).containsExactly("present perfect");
                });
        assertThat(request.learningHistory().recentLessonTitles())
                .containsExactly("Reading History Lesson", "Grammar History Lesson");
    }

    @Test
    void generateCourseRecommendationsRejectsOneSkillQuizHistoryWithoutCompletedEnrollment() throws Exception {
        User teacher = saveUser("teacher@example.com", UserRole.TEACHER);
        StudentScenario scenario = createStudentScenario();
        createApprovedCourse(teacher, "Candidate Course", CourseType.GRAMMAR, false);
        createSubmittedQuizHistory(scenario.student(), teacher, "Grammar History", CourseType.GRAMMAR,
                SkillType.GRAMMAR, "present perfect", false, Instant.parse("2026-01-02T00:00:00Z"));

        mockMvc.perform(post("/api/student/course-recommendations/generate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + scenario.studentToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxItems\":8}"))
                .andExpect(status().isBadRequest());

        verify(aiLearningPathClient, never()).generateCourseRecommendations(any(AiCourseRecommendationRequest.class));
    }

    @Test
    void generateCourseRecommendationsIgnoresInProgressPlacementWithoutHistory() throws Exception {
        User teacher = saveUser("teacher@example.com", UserRole.TEACHER);
        StudentScenario scenario = createStudentScenario();
        createApprovedCourse(teacher, "Candidate Course", CourseType.GRAMMAR, false);
        PlacementAttempt inProgress = new PlacementAttempt();
        inProgress.setUser(scenario.student());
        inProgress.setStatus(PlacementAttemptStatus.IN_PROGRESS);
        inProgress.setStartedAt(Instant.parse("2026-01-01T00:00:00Z"));
        inProgress.setExpiresAt(Instant.parse("2026-01-01T00:45:00Z"));
        inProgress.setScorePercent(0);
        placementAttemptRepository.save(inProgress);

        mockMvc.perform(post("/api/student/course-recommendations/generate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + scenario.studentToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxItems\":8}"))
                .andExpect(status().isBadRequest());

        verify(aiLearningPathClient, never()).generateCourseRecommendations(any(AiCourseRecommendationRequest.class));
    }

    @Test
    void generateCourseRecommendationsSendsStructuredCoverageFromApprovedContentOnly() throws Exception {
        User teacher = saveUser("teacher@example.com", UserRole.TEACHER);
        StudentScenario scenario = createStudentScenario();
        Course course = courseRepository.save(course(teacher, "Coverage Course", CourseType.GRAMMAR));
        Topic topic = topicRepository.save(topic(course, "Coverage Topic"));
        Lesson lesson = lessonRepository.save(lesson(topic, teacher, "Coverage Lesson", false));
        Question approvedQuestion = question(lesson, teacher, "present perfect");
        approvedQuestion.setSkillType(SkillType.GRAMMAR);
        approvedQuestion.setCefrLevel(CefrLevel.B2);
        questionRepository.save(approvedQuestion);
        Question draftQuestion = question(lesson, teacher, "draft knowledge point");
        draftQuestion.setSkillType(SkillType.GRAMMAR);
        draftQuestion.setCefrLevel(CefrLevel.C1);
        draftQuestion.setStatus(ContentStatus.DRAFT);
        questionRepository.save(draftQuestion);
        createSubmittedPlacement(scenario.student(), teacher);
        mockAiCourseRecommendations(List.of(recommendation(course.getId(), "Coverage fit")));

        mockMvc.perform(post("/api/student/course-recommendations/generate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + scenario.studentToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxItems\":8}"))
                .andExpect(status().isOk());

        ArgumentCaptor<AiCourseRecommendationRequest> requestCaptor =
                ArgumentCaptor.forClass(AiCourseRecommendationRequest.class);
        verify(aiLearningPathClient).generateCourseRecommendations(requestCaptor.capture());
        AiCourseRecommendationRequest.CandidateCoursePayload candidate = requestCaptor.getValue()
                .candidateCourses().stream()
                .filter(item -> item.courseId().equals(course.getId()))
                .findFirst()
                .orElseThrow();

        assertThat(candidate.skills()).containsExactly("GRAMMAR");
        assertThat(candidate.skillLevels()).contains(
                new AiCourseRecommendationRequest.SkillLevelPayload("GRAMMAR", "A1"),
                new AiCourseRecommendationRequest.SkillLevelPayload("GRAMMAR", "B2"));
        assertThat(candidate.skillLevels()).doesNotContain(
                new AiCourseRecommendationRequest.SkillLevelPayload("GRAMMAR", "C1"));
        assertThat(candidate.topics()).containsExactly("Coverage Topic");
        assertThat(candidate.knowledgePoints()).containsExactly("present perfect");
    }

    @Test
    void databaseRejectsMultipleActiveCourseRecommendationPathsForSameStudent() throws Exception {
        StudentScenario scenario = createStudentScenario();
        courseRecommendationPathRepository.saveAndFlush(recommendationPath(scenario.student(), LearningPathStatus.ACTIVE));

        assertThrows(DataIntegrityViolationException.class, () ->
                courseRecommendationPathRepository.saveAndFlush(recommendationPath(scenario.student(), LearningPathStatus.ACTIVE)));
    }

    @Test
    void generateCourseRecommendationsReturnsTooManyRequestsAtFreeQuotaAndDoesNotCallAi() throws Exception {
        CourseRecommendationScenario scenario = createSubmittedPlacementAndApprovedCoursesScenario();
        fillFreeQuota(scenario.student(), AiUsageFeature.COURSE_RECOMMENDATION);

        mockMvc.perform(post("/api/student/course-recommendations/generate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + scenario.studentToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxItems\":8}"))
                .andExpect(status().isTooManyRequests());

        verify(aiLearningPathClient, never()).generateCourseRecommendations(any(AiCourseRecommendationRequest.class));
    }

    @Test
    void generatePersistsEvidenceSourceAndGuidanceAndCurrentReturnsThem() throws Exception {
        CourseRecommendationScenario scenario = createSubmittedPlacementAndApprovedCoursesScenario();
        mockAiCourseRecommendations(List.of(recommendation(scenario.grammarCourseId(), "Grammar fit")));

        mockMvc.perform(post("/api/student/course-recommendations/generate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + scenario.studentToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxItems\":8}"))
                .andExpect(status().isOk());

        List<CourseRecommendationPath> activePaths = courseRecommendationPathRepository.findByUserAndStatus(
                scenario.student(), LearningPathStatus.ACTIVE);
        assertThat(activePaths).hasSize(1);
        assertThat(activePaths.getFirst().getEvidenceSource()).isEqualTo("PLACEMENT");
        assertThat(activePaths.getFirst().getGuidanceJson()).isNotBlank();

        mockMvc.perform(get("/api/student/course-recommendations/current")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + scenario.studentToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.evidenceSource").value("PLACEMENT"))
                .andExpect(jsonPath("$.guidance.evidenceSource").value("PLACEMENT"))
                .andExpect(jsonPath("$.guidance.writingStatus").value("NOT_ASSESSED"))
                .andExpect(jsonPath("$.guidance.noMatchingCourse").value(false))
                .andExpect(jsonPath("$.items", hasSize(1)));
    }

    @Test
    void currentCourseRecommendationsAllowsHistoricalPathWithoutEvidenceOrGuidance() throws Exception {
        StudentScenario scenario = createStudentScenario();
        courseRecommendationPathRepository.saveAndFlush(
                recommendationPath(scenario.student(), LearningPathStatus.ACTIVE));

        mockMvc.perform(get("/api/student/course-recommendations/current")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + scenario.studentToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.evidenceSource").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.guidance").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.items", hasSize(0)));
    }

    @Test
    void currentCourseRecommendationsOmitHiddenCourses() throws Exception {
        User teacher = saveUser("teacher@example.com", UserRole.TEACHER);
        StudentScenario scenario = createStudentScenario();
        long visibleCourseId = createApprovedCourse(teacher, "Visible Course", CourseType.GRAMMAR, false);
        long hiddenCourseId = createApprovedCourse(teacher, "Hidden Course", CourseType.VOCABULARY, false);
        createSubmittedPlacement(scenario.student(), teacher);
        mockAiCourseRecommendations(List.of(
                recommendation(visibleCourseId, "Visible fit"),
                recommendation(hiddenCourseId, "Hidden fit")));

        mockMvc.perform(post("/api/student/course-recommendations/generate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + scenario.studentToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxItems\":8}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(2)));

        hideCourse(hiddenCourseId);

        mockMvc.perform(get("/api/student/course-recommendations/current")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + scenario.studentToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].courseId").value(visibleCourseId))
                .andExpect(jsonPath("$.items[*].courseId", not(hasItem((int) hiddenCourseId))));

        hideCourse(visibleCourseId);

        mockMvc.perform(get("/api/student/course-recommendations/current")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + scenario.studentToken()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Course recommendation path not found."));
    }

    @Test
    void generateCourseRecommendationsReturnsNoMatchGuidanceWhenNoEligibleCourseExists() throws Exception {
        User teacher = saveUser("teacher@example.com", UserRole.TEACHER);
        StudentScenario scenario = createStudentScenario();
        createSubmittedPlacement(scenario.student(), teacher);

        mockMvc.perform(post("/api/student/course-recommendations/generate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + scenario.studentToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxItems\":8}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("NO_MATCH"))
                .andExpect(jsonPath("$.id").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.generatedAt").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.source").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.items", hasSize(0)))
                .andExpect(jsonPath("$.evidenceSource").value("PLACEMENT"))
                .andExpect(jsonPath("$.guidance.evidenceSource").value("PLACEMENT"))
                .andExpect(jsonPath("$.guidance.noMatchingCourse").value(true))
                .andExpect(jsonPath("$.guidance.noMatchingCourseNotice").isNotEmpty())
                .andExpect(jsonPath("$.guidance.writingStatus").value("NOT_ASSESSED"));

        verify(aiLearningPathClient, never()).generateCourseRecommendations(any(AiCourseRecommendationRequest.class));
        assertThat(aiUsageEventRepository.findAll()).isEmpty();
    }

    @Test
    void generateCourseRecommendationsReturnsNoMatchWhenAiReturnsNoRecommendationsAndKeepsActivePath() throws Exception {
        CourseRecommendationScenario scenario = createSubmittedPlacementAndApprovedCoursesScenario();
        CourseRecommendationPath existingPath = courseRecommendationPathRepository.save(
                recommendationPath(scenario.student(), LearningPathStatus.ACTIVE));
        mockAiCourseRecommendations(List.of());

        mockMvc.perform(post("/api/student/course-recommendations/generate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + scenario.studentToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxItems\":8}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("NO_MATCH"))
                .andExpect(jsonPath("$.items", hasSize(0)))
                .andExpect(jsonPath("$.guidance.noMatchingCourse").value(true));

        assertThat(courseRecommendationPathRepository.findById(existingPath.getId()).orElseThrow().getStatus())
                .isEqualTo(LearningPathStatus.ACTIVE);
        assertThat(courseRecommendationPathRepository.findByUserAndStatus(
                scenario.student(), LearningPathStatus.ACTIVE)).hasSize(1);
        assertThat(courseRecommendationPathRepository.findByUserAndStatus(
                scenario.student(), LearningPathStatus.ARCHIVED)).isEmpty();
        assertThat(courseRecommendationItemRepository.count()).isZero();
    }

    @Test
    void generateCourseRecommendationsReturnsNoMatchWhenAiRecommendationsBecomeIneligible() throws Exception {
        CourseRecommendationScenario scenario = createSubmittedPlacementAndApprovedCoursesScenario();
        CourseRecommendationPath existingPath = courseRecommendationPathRepository.save(
                recommendationPath(scenario.student(), LearningPathStatus.ACTIVE));
        when(aiLearningPathClient.generateCourseRecommendations(any(AiCourseRecommendationRequest.class)))
                .thenAnswer(invocation -> {
                    Course course = courseRepository.findById(scenario.grammarCourseId()).orElseThrow();
                    course.setStatus(ContentStatus.DRAFT);
                    courseRepository.saveAndFlush(course);
                    return new AiCourseRecommendationResponse(List.of(),
                            List.of(recommendation(scenario.grammarCourseId(), "Stale fit")));
                });

        mockMvc.perform(post("/api/student/course-recommendations/generate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + scenario.studentToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxItems\":8}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("NO_MATCH"))
                .andExpect(jsonPath("$.items", hasSize(0)))
                .andExpect(jsonPath("$.guidance.noMatchingCourse").value(true));

        assertThat(courseRecommendationPathRepository.findById(existingPath.getId()).orElseThrow().getStatus())
                .isEqualTo(LearningPathStatus.ACTIVE);
        assertThat(courseRecommendationItemRepository.count()).isZero();
    }

    @Test
    void generateCourseRecommendationsReturnsServiceUnavailableWhenAiClientFails() throws Exception {
        CourseRecommendationScenario scenario = createSubmittedPlacementAndApprovedCoursesScenario();
        CourseRecommendationPath existingPath = courseRecommendationPathRepository.save(
                recommendationPath(scenario.student(), LearningPathStatus.ACTIVE));
        when(aiLearningPathClient.generateCourseRecommendations(any(AiCourseRecommendationRequest.class)))
                .thenThrow(new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "AI service is unavailable."));

        mockMvc.perform(post("/api/student/course-recommendations/generate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + scenario.studentToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxItems\":8}"))
                .andExpect(status().isServiceUnavailable());

        assertThat(courseRecommendationPathRepository.findById(existingPath.getId()).orElseThrow().getStatus())
                .isEqualTo(LearningPathStatus.ACTIVE);
        assertThat(courseRecommendationItemRepository.count()).isZero();
    }

    @Test
    void generateCourseRecommendationsReturnsServiceUnavailableForMalformedAiBody() throws Exception {
        CourseRecommendationScenario scenario = createSubmittedPlacementAndApprovedCoursesScenario();
        when(aiLearningPathClient.generateCourseRecommendations(any(AiCourseRecommendationRequest.class)))
                .thenReturn(null);

        mockMvc.perform(post("/api/student/course-recommendations/generate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + scenario.studentToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxItems\":8}"))
                .andExpect(status().isServiceUnavailable());

        assertThat(courseRecommendationPathRepository.findByUserAndStatus(
                scenario.student(), LearningPathStatus.ACTIVE)).isEmpty();
    }

    @Test
    void placementStatusEnablesRecommendationsForCompletedEnrollmentWithoutPlacement() throws Exception {
        User teacher = saveUser("teacher@example.com", UserRole.TEACHER);
        StudentScenario scenario = createStudentScenario();
        long completedCourseId = createApprovedCourse(teacher, "Completed Course", CourseType.READING, false);
        createEnrollment(scenario.student(), completedCourseId, EnrollmentStatus.COMPLETED);

        mockMvc.perform(get("/api/student/placement/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + scenario.studentToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.placementCompleted").value(false))
                .andExpect(jsonPath("$.skipped").value(false))
                .andExpect(jsonPath("$.canGenerateRecommendations").value(true));
    }

    @Test
    void placementStatusEnablesRecommendationsForTwoDistinctQuizSkillsWithoutPlacement() throws Exception {
        User teacher = saveUser("teacher@example.com", UserRole.TEACHER);
        StudentScenario scenario = createStudentScenario();
        createSubmittedQuizHistory(scenario.student(), teacher, "Grammar History", CourseType.GRAMMAR,
                SkillType.GRAMMAR, "present perfect", false, Instant.parse("2026-01-02T00:00:00Z"));
        createSubmittedQuizHistory(scenario.student(), teacher, "Reading History", CourseType.READING,
                SkillType.READING, "scanning", true, Instant.parse("2026-01-03T00:00:00Z"));

        mockMvc.perform(get("/api/student/placement/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + scenario.studentToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.placementCompleted").value(false))
                .andExpect(jsonPath("$.canGenerateRecommendations").value(true));
    }

    @Test
    void placementStatusStillRefusesOneSkillHistoryWithoutCompletedEnrollment() throws Exception {
        User teacher = saveUser("teacher@example.com", UserRole.TEACHER);
        StudentScenario scenario = createStudentScenario();
        createSubmittedQuizHistory(scenario.student(), teacher, "Grammar History", CourseType.GRAMMAR,
                SkillType.GRAMMAR, "present perfect", false, Instant.parse("2026-01-02T00:00:00Z"));

        mockMvc.perform(get("/api/student/placement/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + scenario.studentToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canGenerateRecommendations").value(false));
    }

    private CourseRecommendationScenario createSubmittedPlacementAndApprovedCoursesScenario() throws Exception {
        User teacher = saveUser("teacher@example.com", UserRole.TEACHER);
        StudentScenario student = createStudentScenario();
        long grammarCourseId = createApprovedCourse(teacher, "Grammar Course", CourseType.GRAMMAR, false);
        long vocabularyCourseId = createApprovedCourse(teacher, "Vocabulary Course", CourseType.VOCABULARY, false);
        createApprovedCourse(teacher, "Placement Only Course", CourseType.GRAMMAR, true);
        createSubmittedPlacement(student.student(), teacher);
        return new CourseRecommendationScenario(student.student(), student.studentToken(), grammarCourseId, vocabularyCourseId);
    }

    private StudentScenario createStudentScenario() throws Exception {
        User student = saveUser("student@example.com", UserRole.STUDENT);
        return new StudentScenario(student, loginAndGetAccessToken(student.getEmail()));
    }

    private void createSubmittedPlacement(User student, User teacher) {
        Course course = courseRepository.save(course(teacher, "Placement", CourseType.GRAMMAR));
        Topic topic = topicRepository.save(topic(course, "Placement Topic"));
        Lesson lesson = lessonRepository.save(lesson(topic, teacher, "Placement Lesson", true));
        Question question = questionRepository.save(question(lesson, teacher, "grammar"));
        QuestionOption option = questionOptionRepository.save(option(question, true));
        PlacementAttempt attempt = new PlacementAttempt();
        attempt.setUser(student);
        attempt.setStatus(PlacementAttemptStatus.SUBMITTED);
        attempt.setStartedAt(Instant.parse("2026-01-01T00:00:00Z"));
        attempt.setSubmittedAt(Instant.parse("2026-01-01T00:10:00Z"));
        attempt.setExpiresAt(Instant.parse("2026-01-01T00:20:00Z"));
        attempt.setScorePercent(0);
        attempt = placementAttemptRepository.save(attempt);
        PlacementAttemptQuestion attemptQuestion = new PlacementAttemptQuestion();
        attemptQuestion.setPlacementAttempt(attempt);
        attemptQuestion.setQuestion(question);
        attemptQuestion.setSequenceOrder(1);
        attemptQuestion.setSkill("GRAMMAR");
        placementAttemptQuestionRepository.save(attemptQuestion);
        PlacementAttemptAnswer answer = new PlacementAttemptAnswer();
        answer.setPlacementAttempt(attempt);
        answer.setQuestion(question);
        answer.setSelectedOption(option);
        answer.setCorrect(false);
        answer.setScorePercent(0);
        placementAttemptAnswerRepository.save(answer);
    }

    private long createApprovedCourse(User teacher, String name, CourseType type, boolean placementOnly) {
        Course course = courseRepository.save(course(teacher, name, type));
        Topic topic = topicRepository.save(topic(course, name + " Topic"));
        lessonRepository.save(lesson(topic, teacher, name + " Lesson", placementOnly));
        return course.getId();
    }

    private void hideCourse(long courseId) {
        jdbcTemplate.update("""
                UPDATE courses
                SET status = 'HIDDEN', hidden_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """, courseId);
    }

    private CourseEnrollment createEnrollment(User student, long courseId, EnrollmentStatus status) {
        Course course = courseRepository.findById(courseId).orElseThrow();
        CourseEnrollment enrollment = new CourseEnrollment();
        enrollment.setUser(student);
        enrollment.setCourse(course);
        enrollment.setStatus(status);
        enrollment.setProgressPercent(status == EnrollmentStatus.COMPLETED ? 100 : 0);
        enrollment.setCompletedAt(status == EnrollmentStatus.COMPLETED ? Instant.parse("2026-01-04T00:00:00Z") : null);
        return courseEnrollmentRepository.save(enrollment);
    }

    private void createSubmittedQuizHistory(User student, User teacher, String name, CourseType courseType,
            SkillType skill, String knowledgePoint, boolean correct, Instant submittedAt) {
        Course course = courseRepository.save(course(teacher, name, courseType));
        Topic topic = topicRepository.save(topic(course, name + " Topic"));
        Lesson lesson = lesson(topic, teacher, name + " Lesson", false);
        lesson.setSkillType(skill);
        lesson = lessonRepository.save(lesson);
        Question question = question(lesson, teacher, knowledgePoint);
        question.setSkillType(skill);
        question = questionRepository.save(question);

        CourseEnrollment enrollment = createEnrollment(student, course.getId(), EnrollmentStatus.ACTIVE);
        QuizAttempt attempt = new QuizAttempt();
        attempt.setUser(student);
        attempt.setCourseEnrollment(enrollment);
        attempt.setLesson(lesson);
        attempt.setStatus(QuizAttemptStatus.SUBMITTED);
        attempt.setScorePercent(correct ? 100 : 0);
        attempt.setEarnedXp(0);
        attempt.setPassed(correct);
        attempt.setSubmittedAt(submittedAt);
        attempt = quizAttemptRepository.save(attempt);

        QuestionAnswer answer = new QuestionAnswer();
        answer.setQuizAttempt(attempt);
        answer.setQuestion(question);
        answer.setAnswerText("persisted answer");
        answer.setCorrect(correct);
        answer.setScorePercent(correct ? 100 : 0);
        answer.setEarnedXp(0);
        answer.setGradingMethod(GradingMethod.EXACT_MATCH);
        questionAnswerRepository.save(answer);
    }

    private Course course(User teacher, String name, CourseType type) {
        Course course = new Course();
        course.setTeacher(teacher);
        course.setName(name);
        course.setDescription(name + " description");
        course.setType(type);
        course.setLevel("A1");
        course.setOrderIndex(1);
        course.setStatus(ContentStatus.APPROVED);
        course.setPublishedAt(Instant.parse("2026-01-01T00:00:00Z"));
        return course;
    }

    private Topic topic(Course course, String name) {
        Topic topic = new Topic();
        topic.setCourse(course);
        topic.setName(name);
        topic.setOrderIndex(1);
        return topic;
    }

    private Lesson lesson(Topic topic, User teacher, String title, boolean placementTest) {
        Lesson lesson = new Lesson();
        lesson.setTopic(topic);
        lesson.setTeacher(teacher);
        lesson.setTitle(title);
        lesson.setDescription(title + " description");
        lesson.setContent(title + " content");
        lesson.setSkillType(SkillType.GRAMMAR);
        lesson.setOrderIndex(1);
        lesson.setXpReward(10);
        lesson.setPlacementTest(placementTest);
        lesson.setStatus(ContentStatus.APPROVED);
        return lesson;
    }

    private Question question(Lesson lesson, User teacher, String knowledgePoint) {
        Question question = new Question();
        question.setLesson(lesson);
        question.setTeacher(teacher);
        question.setType(QuestionType.MULTIPLE_CHOICE);
        question.setQuestionText("Choose the correct answer");
        question.setCorrectAnswer("Correct");
        question.setKnowledgePoint(knowledgePoint);
        question.setOrderIndex(1);
        question.setDifficulty("EASY");
        question.setXpReward(5);
        question.setStatus(ContentStatus.APPROVED);
        return question;
    }

    private QuestionOption option(Question question, boolean correct) {
        QuestionOption option = new QuestionOption();
        option.setQuestion(question);
        option.setOptionText(correct ? "Correct" : "Wrong");
        option.setCorrect(correct);
        option.setOrderIndex(1);
        return option;
    }

    private void mockAiCourseRecommendations(List<AiCourseRecommendationResponse.RecommendationPayload> recommendations) {
        when(aiLearningPathClient.generateCourseRecommendations(any(AiCourseRecommendationRequest.class)))
                .thenReturn(new AiCourseRecommendationResponse(List.of("grammar"), recommendations));
    }

    private AiCourseRecommendationResponse.RecommendationPayload recommendation(long courseId, String reason) {
        return new AiCourseRecommendationResponse.RecommendationPayload(courseId, new BigDecimal("0.9000"), reason);
    }

    private User saveUser(String email, UserRole role) {
        User user = new User();
        user.setEmail(email);
        user.setFullName(role.name() + " User");
        user.setPasswordHash(passwordEncoder.encode("Password123"));
        user.setRole(role);
        user.setActive(true);
        user.setLocked(false);
        user.setMustChangePassword(false);
        return userRepository.save(user);
    }

    private CourseRecommendationPath recommendationPath(User student, LearningPathStatus status) {
        CourseRecommendationPath path = new CourseRecommendationPath();
        path.setUser(student);
        path.setStatus(status);
        path.setSource(LearningPathSource.AI_SERVICE);
        path.setGeneratedAt(Instant.now());
        path.setWeaknessesJson("[]");
        return path;
    }

    private String loginAndGetAccessToken(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "Password123"
                                }
                                """.formatted(email)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
    }

    private void fillFreeQuota(User user, AiUsageFeature feature) {
        for (int i = 0; i < 5; i++) {
            AiUsageEvent event = new AiUsageEvent();
            event.setUser(user);
            event.setFeature(feature);
            event.setUsedAt(Instant.now());
            aiUsageEventRepository.save(event);
        }
    }

    private record StudentScenario(User student, String studentToken) {}

    private record CourseRecommendationScenario(User student, String studentToken, long grammarCourseId, long vocabularyCourseId) {}
}
