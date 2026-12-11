package com.learne.backend.student.learning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learne.backend.domain.auth.User;
import com.learne.backend.domain.auth.UserRepository;
import com.learne.backend.domain.auth.UserRole;
import com.learne.backend.testsupport.TestDatabaseCleaner;
import com.learne.backend.student.learning.enums.PlacementAttemptStatus;
import com.learne.backend.student.learning.repository.CourseRecommendationItemRepository;
import com.learne.backend.student.learning.repository.CourseRecommendationPathRepository;
import com.learne.backend.student.learning.entity.PlacementAttempt;
import com.learne.backend.student.learning.entity.PlacementAttemptQuestion;
import com.learne.backend.student.learning.repository.PlacementAttemptAnswerRepository;
import com.learne.backend.student.learning.repository.PlacementAttemptQuestionRepository;
import com.learne.backend.student.learning.repository.PlacementAttemptRepository;
import com.learne.backend.student.learning.repository.PlacementPreferenceRepository;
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
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@ActiveProfiles("test")
@AutoConfigureMockMvc
@SpringBootTest
class StudentPlacementApiTests {
    @Autowired private EntityManager entityManager;
    @Autowired private UserRepository userRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private TopicRepository topicRepository;
    @Autowired private LessonRepository lessonRepository;
    @Autowired private QuestionRepository questionRepository;
    @Autowired private QuestionOptionRepository questionOptionRepository;
    @Autowired private PlacementAttemptRepository placementAttemptRepository;
    @Autowired private PlacementAttemptQuestionRepository placementAttemptQuestionRepository;
    @Autowired private PlacementAttemptAnswerRepository placementAttemptAnswerRepository;
    @Autowired private PlacementPreferenceRepository placementPreferenceRepository;
    @Autowired private CourseRecommendationPathRepository courseRecommendationPathRepository;
    @Autowired private CourseRecommendationItemRepository courseRecommendationItemRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        TestDatabaseCleaner.clean(jdbcTemplate);
    }

    @Test
    void flywayCreatesPlacementAndCourseRecommendationTables() {
        assertThat(tableExists("PLACEMENT_ATTEMPTS")).isTrue();
        assertThat(tableExists("PLACEMENT_ATTEMPT_QUESTIONS")).isTrue();
        assertThat(tableExists("PLACEMENT_ATTEMPT_ANSWERS")).isTrue();
        assertThat(tableExists("PLACEMENT_PREFERENCES")).isTrue();
        assertThat(tableExists("COURSE_RECOMMENDATION_PATHS")).isTrue();
        assertThat(tableExists("COURSE_RECOMMENDATION_ITEMS")).isTrue();
    }

    private boolean tableExists(String tableName) {
        Number count = (Number) entityManager.createNativeQuery("""
                select count(*)
                from information_schema.tables
                where upper(table_name) = :tableName
                """)
                .setParameter("tableName", tableName)
                .getSingleResult();
        return count.longValue() > 0;
    }

    @Test
    void statusBeforePlacementShowsRecommendationsCannotBeGenerated() throws Exception {
        User student = saveUser("student@example.com", UserRole.STUDENT);
        String studentToken = loginAndGetAccessToken(student.getEmail());

        mockMvc.perform(get("/api/student/placement/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.placementCompleted").value(false))
                .andExpect(jsonPath("$.activeAttemptId").doesNotExist())
                .andExpect(jsonPath("$.skipped").value(false))
                .andExpect(jsonPath("$.canGenerateRecommendations").value(false));
    }

    @Test
    void skipPlacementPersistsPreferenceWithoutEnablingRecommendations() throws Exception {
        User student = saveUser("student@example.com", UserRole.STUDENT);
        String studentToken = loginAndGetAccessToken(student.getEmail());

        mockMvc.perform(post("/api/student/placement/skip")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.placementCompleted").value(false))
                .andExpect(jsonPath("$.activeAttemptId").doesNotExist())
                .andExpect(jsonPath("$.skipped").value(true))
                .andExpect(jsonPath("$.canGenerateRecommendations").value(false));

        assertThat(placementPreferenceRepository.findByUser(student)).isPresent();
    }

    @Test
    void startPlacementCreatesFixedSeventyTwoItemSkillLevelAttempt() throws Exception {
        User teacher = saveUser("teacher@example.com", UserRole.TEACHER);
        User student = saveUser("student@example.com", UserRole.STUDENT);
        String studentToken = loginAndGetAccessToken(student.getEmail());
        createPlacementBank(teacher);

        MvcResult result = mockMvc.perform(post("/api/student/placement/start")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.formatVersion").value(2))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.startedAt").exists())
                .andExpect(jsonPath("$.expiresAt").exists())
                .andExpect(jsonPath("$.remainingSeconds").isNumber())
                .andExpect(jsonPath("$.durationSeconds").value(2700))
                .andExpect(jsonPath("$.questions", hasSize(72)))
                .andExpect(jsonPath("$.questions[0].sequenceOrder").value(1))
                .andExpect(jsonPath("$.questions[71].sequenceOrder").value(72))
                .andExpect(jsonPath("$.questions[0].options", hasSize(2)))
                .andReturn();

        JsonNode questions = objectMapper.readTree(result.getResponse().getContentAsString()).get("questions");
        Map<String, Integer> countsByCell = new HashMap<>();
        Map<String, Integer> countsBySkill = new HashMap<>();
        questions.forEach(question -> {
            countsByCell.merge(question.get("skill").asText() + "|" + question.get("cefrLevel").asText(),
                    1, Integer::sum);
            countsBySkill.merge(question.get("skill").asText(), 1, Integer::sum);
        });
        assertThat(countsByCell).hasSize(24).containsValues(3);
        assertThat(countsBySkill).containsEntry("VOCABULARY", 18)
                .containsEntry("GRAMMAR", 18)
                .containsEntry("READING", 18)
                .containsEntry("LISTENING", 18)
                .doesNotContainKey("WRITING");
    }

    @Test
    void resumingPlacementReturnsTheSameFixedItems() throws Exception {
        User teacher = saveUser("teacher@example.com", UserRole.TEACHER);
        User student = saveUser("student@example.com", UserRole.STUDENT);
        String studentToken = loginAndGetAccessToken(student.getEmail());
        createPlacementBank(teacher, 6);

        MvcResult startResult = mockMvc.perform(post("/api/student/placement/start")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions", hasSize(72)))
                .andReturn();
        JsonNode started = objectMapper.readTree(startResult.getResponse().getContentAsString());
        long attemptId = started.get("id").asLong();

        MvcResult resumedResult = mockMvc.perform(get("/api/student/placement/attempts/%d".formatted(attemptId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.formatVersion").value(2))
                .andExpect(jsonPath("$.durationSeconds").value(2700))
                .andExpect(jsonPath("$.questions", hasSize(72)))
                .andReturn();

        JsonNode resumed = objectMapper.readTree(resumedResult.getResponse().getContentAsString());
        assertThat(questionIds(resumed.get("questions"))).isEqualTo(questionIds(started.get("questions")));
        assertThat(questionIds(resumed.get("questions"))).hasSize(72).doesNotHaveDuplicates();
    }

    @Test
    void placementAttemptIsScopedToOwningStudent() throws Exception {
        User teacher = saveUser("teacher@example.com", UserRole.TEACHER);
        User owner = saveUser("owner@example.com", UserRole.STUDENT);
        User other = saveUser("other@example.com", UserRole.STUDENT);
        String ownerToken = loginAndGetAccessToken(owner.getEmail());
        String otherToken = loginAndGetAccessToken(other.getEmail());
        createPlacementBank(teacher);
        MvcResult result = mockMvc.perform(post("/api/student/placement/start")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andReturn();
        long attemptId = objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/student/placement/attempts/%d".formatted(attemptId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Placement attempt not found."));
    }

    @Test
    void placementQuestionsDoNotExposeAnswersOrOptionCorrectness() throws Exception {
        User teacher = saveUser("teacher@example.com", UserRole.TEACHER);
        User student = saveUser("student@example.com", UserRole.STUDENT);
        String studentToken = loginAndGetAccessToken(student.getEmail());
        createPlacementBank(teacher);

        MvcResult result = mockMvc.perform(post("/api/student/placement/start")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andReturn();

        String body = result.getResponse().getContentAsString();
        assertThat(body).doesNotContain("\"correctAnswer\"")
                .doesNotContain("\"correct\":")
                .doesNotContain("\"isCorrect\"");
    }

    @Test
    void submitPlacementStoresAnswersAndSkillLevelProfiles() throws Exception {
        PlacementScenario scenario = createPlacementQuestionBankScenario();
        long attemptId = startPlacementAndGetAttemptId(scenario.studentToken());

        mockMvc.perform(post("/api/student/placement/attempts/%d/submit".formatted(attemptId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + scenario.studentToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validSkillLevelAnswerPayload(attemptId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.formatVersion").value(2))
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.skillProfiles", hasSize(4)))
                .andExpect(jsonPath("$.skillProfiles[0].cells", hasSize(6)))
                .andExpect(jsonPath("$.totalCorrect").value(72))
                .andExpect(jsonPath("$.totalItems").value(72))
                .andExpect(jsonPath("$.writingStatus").value("NOT_ASSESSED"))
                .andExpect(jsonPath("$.skillStats", hasSize(0)));

        PlacementAttempt attempt = placementAttemptRepository.findById(attemptId).orElseThrow();
        assertThat(placementAttemptAnswerRepository.findByPlacementAttempt(attempt)).hasSize(72);

        mockMvc.perform(get("/api/student/placement/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + scenario.studentToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.placementCompleted").value(true))
                .andExpect(jsonPath("$.canGenerateRecommendations").value(true));
    }

    @Test
    void submitPlacementWithEmptyAnswersGradesAllQuestionsIncorrect() throws Exception {
        PlacementScenario scenario = createPlacementQuestionBankScenario();
        long attemptId = startPlacementAndGetAttemptId(scenario.studentToken());

        mockMvc.perform(post("/api/student/placement/attempts/%d/submit".formatted(attemptId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + scenario.studentToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answers\":[]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.scorePercent").value(0))
                .andExpect(jsonPath("$.totalCorrect").value(0))
                .andExpect(jsonPath("$.totalItems").value(72))
                .andExpect(jsonPath("$.skillProfiles", hasSize(4)))
                .andExpect(jsonPath("$.skillProfiles[0].indicativeBand")
                        .value("BELOW_A1_OR_INSUFFICIENT_EVIDENCE"));

        PlacementAttempt attempt = placementAttemptRepository.findById(attemptId).orElseThrow();
        assertThat(placementAttemptAnswerRepository.findByPlacementAttempt(attempt)).hasSize(72);
    }

    @Test
    void submitPlacementRejectsExpiredAttempt() throws Exception {
        PlacementScenario scenario = createExpiredPlacementAttemptScenario();

        mockMvc.perform(post("/api/student/placement/attempts/%d/submit".formatted(scenario.attemptId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + scenario.studentToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validSkillLevelAnswerPayload(scenario.attemptId())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void submitPlacementPersistsExpiredStatusWhenRejected() throws Exception {
        PlacementScenario scenario = createExpiredPlacementAttemptScenario();

        mockMvc.perform(post("/api/student/placement/attempts/%d/submit".formatted(scenario.attemptId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + scenario.studentToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validSkillLevelAnswerPayload(scenario.attemptId())))
                .andExpect(status().isBadRequest());

        assertThat(placementAttemptRepository.findById(scenario.attemptId()).orElseThrow().getStatus())
                .isEqualTo(PlacementAttemptStatus.EXPIRED);
    }

    @Test
    void submitPlacementRejectsSelectedOptionIdsPayload() throws Exception {
        PlacementScenario scenario = createPlacementQuestionBankScenario();
        long attemptId = startPlacementAndGetAttemptId(scenario.studentToken());

        mockMvc.perform(post("/api/student/placement/attempts/%d/submit".formatted(attemptId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + scenario.studentToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(skillLevelAnswerPayloadWithSelectedOptionIds(attemptId)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void submitPlacementRejectsResubmitWithoutDuplicatingAnswers() throws Exception {
        PlacementScenario scenario = createPlacementQuestionBankScenario();
        long attemptId = startPlacementAndGetAttemptId(scenario.studentToken());

        mockMvc.perform(post("/api/student/placement/attempts/%d/submit".formatted(attemptId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + scenario.studentToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validSkillLevelAnswerPayload(attemptId)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/student/placement/attempts/%d/submit".formatted(attemptId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + scenario.studentToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validSkillLevelAnswerPayload(attemptId)))
                .andExpect(status().isBadRequest());

        PlacementAttempt attempt = placementAttemptRepository.findById(attemptId).orElseThrow();
        assertThat(placementAttemptAnswerRepository.findByPlacementAttempt(attempt)).hasSize(72);
    }

    @Test
    void startPlacementFailsBeforePersistingWhenACellHasFewerThanThreeItems() throws Exception {
        User teacher = saveUser("teacher@example.com", UserRole.TEACHER);
        User student = saveUser("student@example.com", UserRole.STUDENT);
        String studentToken = loginAndGetAccessToken(student.getEmail());
        createPlacementBank(teacher);
        Question removed = questionRepository.findApprovedPlacementQuestionsForCell(SkillType.READING,
                        CefrLevel.B2, com.learne.backend.teacher.content.service.PlacementItemEligibility.OBJECTIVE_QUESTION_TYPES,
                        ContentStatus.APPROVED)
                .stream().findFirst().orElseThrow();
        questionRepository.delete(removed);
        questionRepository.flush();

        mockMvc.perform(post("/api/student/placement/start")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("READING")))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("B2")));

        assertThat(placementAttemptRepository.findAll()).isEmpty();
    }

    @Test
    void legacyAttemptStillSubmitsWithLegacyScoring() throws Exception {
        User teacher = saveUser("teacher@example.com", UserRole.TEACHER);
        User student = saveUser("student@example.com", UserRole.STUDENT);
        String studentToken = loginAndGetAccessToken(student.getEmail());
        Course course = courseRepository.save(course(teacher));
        Topic topic = topicRepository.save(topic(course));
        Lesson lesson = lessonRepository.save(lesson(topic));
        Question question = questionRepository.save(question(lesson, teacher));
        QuestionOption correct = questionOptionRepository.save(option(question, "Correct", true, 1));
        questionOptionRepository.save(option(question, "Wrong", false, 2));

        PlacementAttempt attempt = new PlacementAttempt();
        attempt.setUser(student);
        attempt.setStatus(PlacementAttemptStatus.IN_PROGRESS);
        attempt.setStartedAt(Instant.now());
        attempt.setExpiresAt(Instant.now().plusSeconds(900));
        attempt = placementAttemptRepository.save(attempt);
        PlacementAttemptQuestion legacyItem = new PlacementAttemptQuestion();
        legacyItem.setPlacementAttempt(attempt);
        legacyItem.setQuestion(question);
        legacyItem.setSequenceOrder(1);
        legacyItem.setSkill("GRAMMAR");
        placementAttemptQuestionRepository.save(legacyItem);

        mockMvc.perform(post("/api/student/placement/attempts/%d/submit".formatted(attempt.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("answers", List.of(Map.of(
                                "questionId", question.getId(),
                                "selectedOptionId", correct.getId()))))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.formatVersion").value(1))
                .andExpect(jsonPath("$.scorePercent").value(100))
                .andExpect(jsonPath("$.skillStats", hasSize(1)))
                .andExpect(jsonPath("$.skillProfiles", hasSize(0)))
                .andExpect(jsonPath("$.totalCorrect").value(1))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.writingStatus").value("NOT_ASSESSED"));
    }

    private void createPlacementBank(User teacher) {
        createPlacementBank(teacher, 3);
    }

    private void createPlacementBank(User teacher, int questionsPerCell) {
        for (SkillType skill : List.of(SkillType.VOCABULARY, SkillType.GRAMMAR,
                SkillType.READING, SkillType.LISTENING)) {
            Course course = courseRepository.save(course(teacher));
            Topic topic = topicRepository.save(topic(course));
            for (CefrLevel level : CefrLevel.values()) {
                Lesson lesson = lesson(topic);
                lesson.setSkillType(skill);
                lesson.setTitle(skill.name() + " " + level.name() + " Placement Lesson");
                lesson.setDescription("Placement lesson");
                lesson.setContent("Placement content");
                if (skill == SkillType.LISTENING) {
                    lesson.setAudioUrl("https://media.example/" + skill.name().toLowerCase()
                            + "/" + level.name().toLowerCase() + ".mp3");
                    lesson.setAudioPublicId("learne/listening-audio/" + skill.name().toLowerCase()
                            + "-" + level.name().toLowerCase());
                }
                Lesson savedLesson = lessonRepository.save(lesson);

                for (int index = 1; index <= questionsPerCell; index++) {
                    Question question = question(savedLesson, teacher);
                    question.setSkillType(skill);
                    question.setCefrLevel(level);
                    question.setQuestionText(skill.name() + " " + level.name() + " question " + index);
                    question.setKnowledgePoint(skill.name().toLowerCase() + "-"
                            + level.name().toLowerCase() + "-" + index);
                    question.setOrderIndex(index);
                    Question savedQuestion = questionRepository.save(question);
                    questionOptionRepository.save(option(savedQuestion, "Correct", true, 1));
                    questionOptionRepository.save(option(savedQuestion, "Wrong", false, 2));
                }
            }
        }
    }

    private List<Long> questionIds(JsonNode questions) {
        List<Long> ids = new ArrayList<>();
        questions.forEach(question -> ids.add(question.get("id").asLong()));
        return ids;
    }

    private PlacementScenario createPlacementQuestionBankScenario() throws Exception {
        User teacher = saveUser("teacher@example.com", UserRole.TEACHER);
        User student = saveUser("student@example.com", UserRole.STUDENT);
        createPlacementBank(teacher);
        return new PlacementScenario(loginAndGetAccessToken(student.getEmail()), null);
    }

    private PlacementScenario createExpiredPlacementAttemptScenario() throws Exception {
        PlacementScenario scenario = createPlacementQuestionBankScenario();
        long attemptId = startPlacementAndGetAttemptId(scenario.studentToken());
        PlacementAttempt attempt = placementAttemptRepository.findById(attemptId).orElseThrow();
        attempt.setExpiresAt(Instant.now().minusSeconds(1));
        placementAttemptRepository.save(attempt);
        return new PlacementScenario(scenario.studentToken(), attemptId);
    }

    private long startPlacementAndGetAttemptId(String studentToken) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/student/placement/start")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private String validSkillLevelAnswerPayload(long attemptId) throws Exception {
        PlacementAttempt attempt = placementAttemptRepository.findById(attemptId).orElseThrow();
        List<Map<String, Object>> answers = placementAttemptQuestionRepository
                .findByPlacementAttemptOrderBySequenceOrderAsc(attempt).stream()
                .map(attemptQuestion -> Map.of(
                        "questionId", (Object) attemptQuestion.getId(),
                        "selectedOptionId", (Object) correctSnapshotOptionId(attemptQuestion)))
                .toList();
        return objectMapper.writeValueAsString(Map.of("answers", answers));
    }

    private String skillLevelAnswerPayloadWithSelectedOptionIds(long attemptId) throws Exception {
        PlacementAttempt attempt = placementAttemptRepository.findById(attemptId).orElseThrow();
        List<PlacementAnswerPayload> answers = new ArrayList<>();
        List<PlacementAttemptQuestion> attemptQuestions = placementAttemptQuestionRepository
                .findByPlacementAttemptOrderBySequenceOrderAsc(attempt);
        for (int index = 0; index < attemptQuestions.size(); index++) {
            PlacementAttemptQuestion attemptQuestion = attemptQuestions.get(index);
            Long correctOptionId = correctSnapshotOptionId(attemptQuestion);
            List<Long> selectedOptionIds = index == 0
                    ? List.of(correctOptionId, wrongSnapshotOptionId(attemptQuestion))
                    : null;
            answers.add(new PlacementAnswerPayload(attemptQuestion.getId(), correctOptionId, selectedOptionIds));
        }
        return objectMapper.writeValueAsString(Map.of("answers", answers));
    }

    private Long correctSnapshotOptionId(PlacementAttemptQuestion attemptQuestion) {
        return attemptQuestion.getOptions().stream()
                .filter(option -> option.isCorrect())
                .findFirst()
                .orElseThrow()
                .getId();
    }

    private Long wrongSnapshotOptionId(PlacementAttemptQuestion attemptQuestion) {
        return attemptQuestion.getOptions().stream()
                .filter(option -> !option.isCorrect())
                .findFirst()
                .orElseThrow()
                .getId();
    }

    private Course course(User teacher) {
        Course course = new Course();
        course.setTeacher(teacher);
        course.setName("Placement course " + java.util.UUID.randomUUID());
        course.setDescription("Placement bank");
        course.setType(CourseType.COMPREHENSIVE);
        course.setLevel("A1");
        course.setOrderIndex(1);
        course.setStatus(ContentStatus.APPROVED);
        return course;
    }

    private Topic topic(Course course) {
        Topic topic = new Topic();
        topic.setCourse(course);
        topic.setName("Placement basics");
        topic.setOrderIndex(1);
        return topic;
    }

    private Lesson lesson(Topic topic) {
        Lesson lesson = new Lesson();
        lesson.setTopic(topic);
        lesson.setTeacher(topic.getCourse().getTeacher());
        lesson.setTitle("Placement lesson");
        lesson.setSkillType(SkillType.GRAMMAR);
        lesson.setOrderIndex(1);
        lesson.setXpReward(10);
        lesson.setPlacementTest(true);
        lesson.setStatus(ContentStatus.APPROVED);
        return lesson;
    }

    private Question question(Lesson lesson, User teacher) {
        Question question = new Question();
        question.setLesson(lesson);
        question.setTeacher(teacher);
        question.setType(QuestionType.MULTIPLE_CHOICE);
        question.setQuestionText("Placement question");
        question.setExplanation("Placement explanation");
        question.setCorrectAnswer("Correct");
        question.setDifficulty("EASY");
        question.setXpReward(5);
        question.setStatus(ContentStatus.APPROVED);
        return question;
    }

    private QuestionOption option(Question question, String text, boolean correct, int orderIndex) {
        QuestionOption option = new QuestionOption();
        option.setQuestion(question);
        option.setOptionText(text);
        option.setCorrect(correct);
        option.setOrderIndex(orderIndex);
        return option;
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

    private record PlacementScenario(String studentToken, Long attemptId) {}

    private record PlacementAnswerPayload(Long questionId, Long selectedOptionId, List<Long> selectedOptionIds) {}
}
