package com.learne.backend.student.learning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learne.backend.domain.auth.User;
import com.learne.backend.domain.auth.UserRepository;
import com.learne.backend.domain.auth.UserRole;
import com.learne.backend.shared.api.ApiException;
import com.learne.backend.testsupport.TestDatabaseCleaner;
import com.learne.backend.student.learning.dto.PlacementAttemptResponse;
import com.learne.backend.student.learning.dto.PlacementCellResultResponse;
import com.learne.backend.student.learning.dto.PlacementQuestionResponse;
import com.learne.backend.student.learning.dto.PlacementSkillProfileResponse;
import com.learne.backend.student.learning.dto.SubmitPlacementAnswerRequest;
import com.learne.backend.student.learning.dto.SubmitPlacementRequest;
import com.learne.backend.student.learning.dto.SubmitPlacementResponse;
import com.learne.backend.student.learning.entity.CourseRecommendationItem;
import com.learne.backend.student.learning.entity.CourseRecommendationPath;
import com.learne.backend.student.learning.entity.PlacementAttempt;
import com.learne.backend.student.learning.entity.PlacementAttemptAnswer;
import com.learne.backend.student.learning.entity.PlacementAttemptQuestion;
import com.learne.backend.student.learning.entity.PlacementAttemptQuestionOption;
import com.learne.backend.student.learning.entity.PlacementPreference;
import com.learne.backend.student.learning.enums.LearningPathSource;
import com.learne.backend.student.learning.enums.LearningPathStatus;
import com.learne.backend.student.learning.enums.PlacementAttemptStatus;
import com.learne.backend.student.learning.repository.CourseRecommendationItemRepository;
import com.learne.backend.student.learning.repository.CourseRecommendationPathRepository;
import com.learne.backend.student.learning.repository.PlacementAttemptAnswerRepository;
import com.learne.backend.student.learning.repository.PlacementAttemptQuestionRepository;
import com.learne.backend.student.learning.repository.PlacementAttemptRepository;
import com.learne.backend.student.learning.repository.PlacementPreferenceRepository;
import com.learne.backend.student.learning.service.PlacementAttemptSnapshotFactory;
import com.learne.backend.student.learning.service.StudentPlacementService;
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
import com.learne.backend.teacher.content.repository.CourseRepository;
import com.learne.backend.teacher.content.repository.LessonRepository;
import com.learne.backend.teacher.content.repository.QuestionOptionRepository;
import com.learne.backend.teacher.content.repository.QuestionRepository;
import com.learne.backend.teacher.content.repository.TopicRepository;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@ActiveProfiles("test")
@SpringBootTest
@Transactional
class StudentPlacementServiceTests {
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
    @Autowired private StudentPlacementService placementService;
    @Autowired private EntityManager entityManager;
    @Autowired private JdbcTemplate jdbcTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @BeforeEach
    void setUp() {
        // Other Spring test classes commit placement-bank rows that would otherwise leak into these
        // cell-quota assertions. Deletes participate in this test's transaction and roll back with it.
        TestDatabaseCleaner.clean(jdbcTemplate);
    }

    @Test
    void placementRepositoriesPersistAttemptsQuestionsAnswersAndPreferences() {
        User student = userRepository.save(user("student", UserRole.STUDENT));
        User teacher = userRepository.save(user("teacher", UserRole.TEACHER));
        Course course = courseRepository.save(course(teacher));
        Topic topic = topicRepository.save(topic(course));
        Lesson lesson = lessonRepository.save(lesson(topic));
        Question question = questionRepository.save(question(lesson, teacher));
        QuestionOption selectedOption = questionOptionRepository.save(option(question, true));

        PlacementAttempt olderAttempt = placementAttemptRepository.save(placementAttempt(student,
                PlacementAttemptStatus.IN_PROGRESS, Instant.parse("2026-01-01T00:00:00Z")));
        PlacementAttempt latestAttempt = placementAttemptRepository.save(placementAttempt(student,
                PlacementAttemptStatus.IN_PROGRESS, Instant.parse("2026-01-02T00:00:00Z")));
        placementAttemptRepository.save(placementAttempt(student,
                PlacementAttemptStatus.SUBMITTED, Instant.parse("2026-01-03T00:00:00Z")));

        Question secondQuestion = questionRepository.save(question(lesson, teacher));
        PlacementAttemptQuestion second = placementAttemptQuestionRepository.save(
                placementAttemptQuestion(latestAttempt, question, 2, "GRAMMAR"));
        PlacementAttemptQuestion first = placementAttemptQuestionRepository.save(
                placementAttemptQuestion(latestAttempt, secondQuestion, 1, "VOCABULARY"));
        PlacementAttemptAnswer answer = placementAttemptAnswerRepository.save(
                placementAttemptAnswer(latestAttempt, question, selectedOption));
        PlacementPreference preference = placementPreferenceRepository.save(placementPreference(student));

        assertThat(placementAttemptRepository.findFirstByUserAndStatusOrderByStartedAtDesc(
                student, PlacementAttemptStatus.IN_PROGRESS)).contains(latestAttempt);
        assertThat(placementAttemptRepository.findByIdAndUser(latestAttempt.getId(), student)).contains(latestAttempt);
        assertThat(placementAttemptRepository.findByUserAndStatus(student, PlacementAttemptStatus.IN_PROGRESS))
                .containsExactlyInAnyOrder(olderAttempt, latestAttempt);
        assertThat(placementAttemptQuestionRepository.findByPlacementAttemptOrderBySequenceOrderAsc(latestAttempt))
                .containsExactly(first, second);
        assertThat(placementAttemptAnswerRepository.findByPlacementAttempt(latestAttempt)).containsExactly(answer);
        assertThat(placementPreferenceRepository.findByUser(student)).contains(preference);
    }

    @Test
    void approvedPlacementCellQueryRequiresAuthoritativeSkillAndCefrLevel() {
        User teacher = userRepository.save(user("teacher", UserRole.TEACHER));
        Course course = courseRepository.save(course(teacher));
        Topic topic = topicRepository.save(topic(course));
        Lesson lesson = lessonRepository.save(lesson(topic));

        Question eligible = questionRepository.save(placementQuestion(lesson, teacher, SkillType.GRAMMAR, CefrLevel.A2));
        questionRepository.save(placementQuestion(lesson, teacher, SkillType.GRAMMAR, CefrLevel.B1));
        questionRepository.save(placementQuestion(lesson, teacher, SkillType.VOCABULARY, CefrLevel.A2));
        Question missingLevel = question(lesson, teacher);
        missingLevel.setSkillType(SkillType.GRAMMAR);
        missingLevel.setKnowledgePoint("present simple");
        questionRepository.save(missingLevel);

        assertThat(questionRepository.findApprovedPlacementQuestionsForCell(SkillType.GRAMMAR, CefrLevel.A2,
                PlacementItemEligibility.OBJECTIVE_QUESTION_TYPES, ContentStatus.APPROVED))
                .containsExactly(eligible);
    }

    @Test
    void snapshotAttemptResponseExposesFormatAndMetadataWithoutGradingMaterial() throws Exception {
        User student = userRepository.save(user("student", UserRole.STUDENT));
        User teacher = userRepository.save(user("teacher", UserRole.TEACHER));
        Course course = courseRepository.save(course(teacher));
        Topic topic = topicRepository.save(topic(course));
        Lesson lesson = lessonRepository.save(lesson(topic));
        Question source = placementQuestion(lesson, teacher, SkillType.GRAMMAR, CefrLevel.A2);
        source.setQuestionText("Snapshot question text");
        source.setExplanation("Private explanation");
        Question sourceQuestion = questionRepository.save(source);
        questionOptionRepository.save(option(sourceQuestion, "Correct snapshot option", true, 1));
        questionOptionRepository.save(option(sourceQuestion, "Wrong snapshot option", false, 2));

        PlacementAttempt attempt = placementAttempt(student, PlacementAttemptStatus.IN_PROGRESS,
                Instant.parse("2026-01-01T00:00:00Z"));
        attempt.setFormatVersion(PlacementAttempt.FORMAT_VERSION_SKILL_LEVEL);
        attempt = placementAttemptRepository.save(attempt);
        PlacementItemEligibility.PlacementItemMetadata metadata =
                PlacementItemEligibility.requireEligible(sourceQuestion);
        PlacementAttemptQuestion snapshot = PlacementAttemptSnapshotFactory.capture(attempt, metadata, 1);
        placementAttemptQuestionRepository.saveAndFlush(snapshot);
        long snapshotOptionId = snapshot.getOptions().getFirst().getId();
        entityManager.clear();

        PlacementAttemptResponse response = placementService.getAttempt(student, attempt.getId());

        assertThat(response.formatVersion()).isEqualTo(PlacementAttempt.FORMAT_VERSION_SKILL_LEVEL);
        assertThat(response.questions()).hasSize(1);
        assertThat(response.questions().get(0).cefrLevel()).isEqualTo("A2");
        assertThat(response.questions().get(0).knowledgePoint()).isEqualTo("present simple");
        assertThat(response.questions().get(0).options()).hasSize(2);
        assertThat(response.questions().get(0).options().get(0).id()).isEqualTo(snapshotOptionId);

        String json = objectMapper.writeValueAsString(response);
        JsonNode root = objectMapper.readTree(json);
        JsonNode question = root.get("questions").get(0);
        assertThat(question.has("correctAnswer")).isFalse();
        assertThat(question.has("explanation")).isFalse();
        assertThat(question.has("transcript")).isFalse();
        question.get("options").forEach(option -> assertThat(option.has("correct")).isFalse());
        assertThat(json).doesNotContain("Private explanation", "correctAnswer", "isCorrect");
    }

    @Test
    void snapshotSurvivesSourceQuestionAndOptionEdits() {
        User student = userRepository.save(user("student", UserRole.STUDENT));
        User teacher = userRepository.save(user("teacher", UserRole.TEACHER));
        Course course = courseRepository.save(course(teacher));
        Topic topic = topicRepository.save(topic(course));
        Lesson lesson = lessonRepository.save(lesson(topic));
        Question source = placementQuestion(lesson, teacher, SkillType.GRAMMAR, CefrLevel.A2);
        source.setQuestionText("Original question");
        source.setKnowledgePoint("original point");
        source.setCorrectAnswer("Original answer");
        Question sourceQuestion = questionRepository.save(source);
        questionOptionRepository.save(option(sourceQuestion, "Original correct", true, 1));
        questionOptionRepository.save(option(sourceQuestion, "Original wrong", false, 2));

        PlacementAttempt attempt = placementAttempt(student, PlacementAttemptStatus.IN_PROGRESS,
                Instant.parse("2026-01-01T00:00:00Z"));
        attempt.setFormatVersion(PlacementAttempt.FORMAT_VERSION_SKILL_LEVEL);
        attempt = placementAttemptRepository.save(attempt);
        PlacementAttemptQuestion snapshot = PlacementAttemptSnapshotFactory.capture(attempt,
                PlacementItemEligibility.requireEligible(sourceQuestion), 1);
        placementAttemptQuestionRepository.saveAndFlush(snapshot);
        entityManager.clear();

        Question editableSource = questionRepository.findById(sourceQuestion.getId()).orElseThrow();
        editableSource.setQuestionText("Edited question");
        editableSource.setKnowledgePoint("edited point");
        editableSource.setCorrectAnswer("Edited answer");
        editableSource.getOptions().forEach(option -> {
            option.setOptionText("Edited option");
            option.setCorrect(false);
        });
        questionRepository.saveAndFlush(editableSource);
        entityManager.clear();

        PlacementAttemptQuestion reread = placementAttemptQuestionRepository
                .findByPlacementAttemptOrderBySequenceOrderAsc(attempt).getFirst();
        assertThat(reread.getQuestionText()).isEqualTo("Original question");
        assertThat(reread.getKnowledgePoint()).isEqualTo("original point");
        assertThat(reread.getCorrectAnswer()).isEqualTo("Original answer");
        assertThat(reread.getOptions()).hasSize(2);
        assertThat(reread.getOptions().getFirst().getOptionText()).isEqualTo("Original correct");
        assertThat(reread.getOptions().getFirst().isCorrect()).isTrue();
    }

    @Test
    void snapshotOptionsGetDenseOrderWhenSourceOptionsShareOrderIndex() {
        User student = userRepository.save(user("student", UserRole.STUDENT));
        User teacher = userRepository.save(user("teacher", UserRole.TEACHER));
        Course course = courseRepository.save(course(teacher));
        Topic topic = topicRepository.save(topic(course));
        Lesson lesson = lessonRepository.save(lesson(topic));
        Question source = placementQuestion(lesson, teacher, SkillType.GRAMMAR, CefrLevel.A2);
        Question sourceQuestion = questionRepository.save(source);
        QuestionOption first = questionOptionRepository.save(option(sourceQuestion, "First duplicate order", true, 0));
        QuestionOption second = questionOptionRepository.save(option(sourceQuestion, "Second duplicate order", false, 0));

        PlacementAttempt attempt = placementAttempt(student, PlacementAttemptStatus.IN_PROGRESS,
                Instant.parse("2026-01-01T00:00:00Z"));
        attempt.setFormatVersion(PlacementAttempt.FORMAT_VERSION_SKILL_LEVEL);
        attempt = placementAttemptRepository.save(attempt);
        PlacementAttemptQuestion snapshot = PlacementAttemptSnapshotFactory.capture(attempt,
                PlacementItemEligibility.requireEligible(sourceQuestion), 1);

        placementAttemptQuestionRepository.saveAndFlush(snapshot);

        assertThat(snapshot.getOptions()).extracting(PlacementAttemptQuestionOption::getOrderIndex)
                .containsExactly(1, 2);
        assertThat(snapshot.getOptions()).extracting(PlacementAttemptQuestionOption::getOptionText)
                .containsExactly("First duplicate order", "Second duplicate order");
        assertThat(snapshot.getOptions()).extracting(PlacementAttemptQuestionOption::getSourceOptionId)
                .containsExactly(first.getId(), second.getId());
    }

    @Test
    void listeningSnapshotExposesManagedAudioReferenceWithoutTranscriptOrAnswerKey() throws Exception {
        User student = userRepository.save(user("student", UserRole.STUDENT));
        User teacher = userRepository.save(user("teacher", UserRole.TEACHER));
        Course course = courseRepository.save(course(teacher));
        Topic topic = topicRepository.save(topic(course));
        Lesson lesson = lesson(topic);
        lesson.setSkillType(SkillType.LISTENING);
        lesson.setAudioUrl("https://media.example/listening/lesson.mp3");
        lesson.setAudioPublicId("learne/listening-audio/lesson");
        lesson.setContent("Server-only listening transcript");
        Lesson listeningLesson = lessonRepository.save(lesson);
        Question source = placementQuestion(listeningLesson, teacher, SkillType.LISTENING, CefrLevel.B1);
        source.setQuestionText("What did the speaker say?");
        Question sourceQuestion = questionRepository.save(source);
        questionOptionRepository.save(option(sourceQuestion, "Correct answer", true, 1));
        questionOptionRepository.save(option(sourceQuestion, "Wrong answer", false, 2));

        PlacementAttempt attempt = placementAttempt(student, PlacementAttemptStatus.IN_PROGRESS,
                Instant.parse("2026-01-01T00:00:00Z"));
        attempt.setFormatVersion(PlacementAttempt.FORMAT_VERSION_SKILL_LEVEL);
        attempt = placementAttemptRepository.save(attempt);
        placementAttemptQuestionRepository.saveAndFlush(PlacementAttemptSnapshotFactory.capture(attempt,
                PlacementItemEligibility.requireEligible(sourceQuestion), 1));
        entityManager.clear();

        PlacementAttemptResponse response = placementService.getAttempt(student, attempt.getId());

        assertThat(response.questions().getFirst().skill()).isEqualTo("LISTENING");
        assertThat(response.questions().getFirst().cefrLevel()).isEqualTo("B1");
        assertThat(response.questions().getFirst().listeningAudioUrl())
                .isEqualTo("https://media.example/listening/lesson.mp3");
        assertThat(response.questions().getFirst().listeningAudioPublicId())
                .isEqualTo("learne/listening-audio/lesson");
        String json = objectMapper.writeValueAsString(response);
        assertThat(json).doesNotContain("Server-only listening transcript", "correctAnswer", "isCorrect");
    }

    @Test
    void legacyAttemptResponseKeepsFormatVersionOneAndReadsStoredLegacyShape() {
        User student = userRepository.save(user("student", UserRole.STUDENT));
        User teacher = userRepository.save(user("teacher", UserRole.TEACHER));
        Course course = courseRepository.save(course(teacher));
        Topic topic = topicRepository.save(topic(course));
        Lesson lesson = lessonRepository.save(lesson(topic));
        Question source = questionRepository.save(question(lesson, teacher));

        PlacementAttempt attempt = placementAttemptRepository.save(placementAttempt(student,
                PlacementAttemptStatus.IN_PROGRESS, Instant.parse("2026-01-01T00:00:00Z")));
        placementAttemptQuestionRepository.save(placementAttemptQuestion(attempt, source, 1, "WRITING"));

        PlacementAttemptResponse response = placementService.getAttempt(student, attempt.getId());

        assertThat(response.formatVersion()).isEqualTo(PlacementAttempt.FORMAT_VERSION_LEGACY);
        assertThat(response.questions()).hasSize(1);
        assertThat(response.questions().get(0).questionText()).isEqualTo("Choose the correct answer");
        assertThat(response.questions().get(0).cefrLevel()).isNull();
    }

    @Test
    void courseRecommendationRepositoriesPersistPathsAndOrderedItems() {
        User student = userRepository.save(user("student", UserRole.STUDENT));
        User teacher = userRepository.save(user("teacher", UserRole.TEACHER));
        Course grammarCourse = courseRepository.save(course(teacher));
        Course vocabularyCourse = courseRepository.save(course(teacher));

        CourseRecommendationPath archivedPath = courseRecommendationPathRepository.save(
                recommendationPath(student, LearningPathStatus.ARCHIVED, Instant.parse("2026-01-01T00:00:00Z")));
        CourseRecommendationPath olderArchivedPath = courseRecommendationPathRepository.save(
                recommendationPath(student, LearningPathStatus.ARCHIVED, Instant.parse("2026-01-02T00:00:00Z")));
        CourseRecommendationPath latestActivePath = courseRecommendationPathRepository.save(
                recommendationPath(student, LearningPathStatus.ACTIVE, Instant.parse("2026-01-03T00:00:00Z")));
        CourseRecommendationItem second = courseRecommendationItemRepository.save(
                recommendationItem(latestActivePath, vocabularyCourse, 2, "Build vocabulary", new BigDecimal("0.7500")));
        CourseRecommendationItem first = courseRecommendationItemRepository.save(
                recommendationItem(latestActivePath, grammarCourse, 1, "Review grammar", new BigDecimal("0.9500")));

        assertThat(courseRecommendationPathRepository.findByUserAndStatus(student, LearningPathStatus.ACTIVE))
                .containsExactly(latestActivePath);
        assertThat(courseRecommendationPathRepository.findByUserAndStatus(student, LearningPathStatus.ARCHIVED))
                .containsExactlyInAnyOrder(archivedPath, olderArchivedPath);
        assertThat(courseRecommendationPathRepository.findFirstByUserAndStatusOrderByGeneratedAtDesc(
                student, LearningPathStatus.ACTIVE)).contains(latestActivePath);
        assertThat(courseRecommendationItemRepository.findByPathOrderBySequenceOrderAsc(latestActivePath))
                .containsExactly(first, second);
    }

    private static final List<SkillType> PLACEMENT_SKILLS = List.of(
            SkillType.VOCABULARY, SkillType.GRAMMAR, SkillType.READING, SkillType.LISTENING);

    @Test
    void startCreatesFixedSeventyTwoItemSkillLevelAttempt() {
        User teacher = userRepository.save(user("teacher", UserRole.TEACHER));
        User student = userRepository.save(user("student", UserRole.STUDENT));
        createSkillLevelBank(teacher, 3);

        PlacementAttemptResponse response = placementService.start(student);

        assertThat(response.formatVersion()).isEqualTo(PlacementAttempt.FORMAT_VERSION_SKILL_LEVEL);
        assertThat(response.durationSeconds()).isEqualTo(2700);
        assertThat(response.questions()).hasSize(72);
        assertThat(java.time.Duration.between(response.startedAt(), response.expiresAt()).getSeconds())
                .isEqualTo(2700);
        assertThat(response.questions()).extracting(PlacementQuestionResponse::sequenceOrder)
                .containsExactlyElementsOf(IntStream.rangeClosed(1, 72).boxed().toList());

        Map<String, Long> countsByCell = response.questions().stream().collect(Collectors.groupingBy(
                question -> cellKey(SkillType.valueOf(question.skill()), CefrLevel.valueOf(question.cefrLevel())),
                LinkedHashMap::new, Collectors.counting()));
        assertThat(countsByCell).hasSize(24);
        for (SkillType skill : PLACEMENT_SKILLS) {
            for (CefrLevel level : CefrLevel.values()) {
                assertThat(countsByCell).containsEntry(cellKey(skill, level), 3L);
            }
        }
        assertThat(response.questions()).extracting(PlacementQuestionResponse::skill)
                .containsOnly("VOCABULARY", "GRAMMAR", "READING", "LISTENING");

        List<PlacementAttemptQuestion> items = attemptQuestions(response.id());
        assertThat(items).extracting(item -> item.getQuestion().getId()).doesNotHaveDuplicates();
        assertThat(items).extracting(item -> item.getSkill()).doesNotContain("WRITING");
    }

    @Test
    void startFailsBeforePersistingWhenAnyCellHasTooFewEligibleItems() {
        User teacher = userRepository.save(user("teacher", UserRole.TEACHER));
        User student = userRepository.save(user("student", UserRole.STUDENT));
        Map<String, List<Question>> bank = createSkillLevelBank(teacher, 3);
        questionRepository.delete(bank.get(cellKey(SkillType.READING, CefrLevel.B2)).getFirst());
        questionRepository.flush();
        long attemptsBefore = placementAttemptRepository.count();

        assertThatThrownBy(() -> placementService.start(student))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("READING")
                .hasMessageContaining("B2");
        assertThat(placementAttemptRepository.count()).isEqualTo(attemptsBefore);
    }

    @Test
    void startExcludesCellItemsThatFailEligibilityValidation() {
        User teacher = userRepository.save(user("teacher", UserRole.TEACHER));
        User student = userRepository.save(user("student", UserRole.STUDENT));
        Map<String, List<Question>> bank = createSkillLevelBank(teacher, 3);
        Question listening = bank.get(cellKey(SkillType.LISTENING, CefrLevel.C1)).getFirst();
        Lesson lesson = listening.getLesson();
        lesson.setAudioUrl(null);
        lesson.setAudioPublicId(null);
        lessonRepository.saveAndFlush(lesson);
        long attemptsBefore = placementAttemptRepository.count();

        assertThatThrownBy(() -> placementService.start(student))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("LISTENING")
                .hasMessageContaining("C1");
        assertThat(placementAttemptRepository.count()).isEqualTo(attemptsBefore);
    }

    @Test
    void selectionIsAttemptSpecificAndResumeReturnsTheSameItems() {
        User teacher = userRepository.save(user("teacher", UserRole.TEACHER));
        User student = userRepository.save(user("student", UserRole.STUDENT));
        createSkillLevelBank(teacher, 6);

        PlacementAttemptResponse first = placementService.start(student);
        Set<Long> firstItems = sourceQuestionIds(first.id());

        PlacementAttemptResponse resumed = placementService.getAttempt(student, first.id());
        assertThat(sourceQuestionIds(resumed.id())).isEqualTo(firstItems);
        assertThat(resumed.questions()).hasSize(72);

        PlacementAttempt firstAttempt = placementAttemptRepository.findById(first.id()).orElseThrow();
        firstAttempt.setStatus(PlacementAttemptStatus.EXPIRED);
        placementAttemptRepository.saveAndFlush(firstAttempt);

        PlacementAttemptResponse second = placementService.start(student);
        Set<Long> secondItems = sourceQuestionIds(second.id());

        assertThat(second.id()).isNotEqualTo(first.id());
        assertThat(secondItems).hasSize(72).isNotEqualTo(firstItems);
        assertThat(firstItems).doesNotHaveDuplicates();
        assertThat(secondItems).doesNotHaveDuplicates();
    }

    @Test
    void exactlyThreeEligibleItemsSelectsTheWholeCellPool() {
        User teacher = userRepository.save(user("teacher", UserRole.TEACHER));
        User student = userRepository.save(user("student", UserRole.STUDENT));
        Map<String, List<Question>> bank = createSkillLevelBank(teacher, 3);

        PlacementAttemptResponse response = placementService.start(student);

        Set<Long> pool = bank.get(cellKey(SkillType.GRAMMAR, CefrLevel.A2)).stream()
                .map(Question::getId).collect(Collectors.toCollection(LinkedHashSet::new));
        Set<Long> selected = attemptQuestions(response.id()).stream()
                .filter(item -> item.getSkill().equals("GRAMMAR")
                        && item.getCefrLevel() == CefrLevel.A2)
                .map(item -> item.getQuestion().getId())
                .collect(Collectors.toCollection(LinkedHashSet::new));
        assertThat(selected).containsExactlyInAnyOrderElementsOf(pool);
    }

    @Test
    void submitPassesCellAtTwoOfThreeAndMarksNonMonotonicBandLowConfidence() {
        User teacher = userRepository.save(user("teacher", UserRole.TEACHER));
        User student = userRepository.save(user("student", UserRole.STUDENT));
        createSkillLevelBank(teacher, 3);
        PlacementAttemptResponse attempt = placementService.start(student);

        Map<String, Integer> correctByCell = new HashMap<>();
        correctByCell.put(cellKey(SkillType.VOCABULARY, CefrLevel.A1), 2);
        correctByCell.put(cellKey(SkillType.VOCABULARY, CefrLevel.A2), 1);
        correctByCell.put(cellKey(SkillType.VOCABULARY, CefrLevel.B1), 3);

        SubmitPlacementResponse response = placementService.submit(student, attempt.id(),
                requestWithCorrectCounts(attempt.id(), correctByCell));

        PlacementSkillProfileResponse profile = profile(response, SkillType.VOCABULARY);
        assertThat(profile.indicativeBand()).isEqualTo("A1");
        assertThat(profile.confidence()).isEqualTo("LOW");
        assertThat(cell(profile, SkillType.VOCABULARY, CefrLevel.A1).correctCount()).isEqualTo(2);
        assertThat(cell(profile, SkillType.VOCABULARY, CefrLevel.A1).passed()).isTrue();
        assertThat(cell(profile, SkillType.VOCABULARY, CefrLevel.A2).passed()).isFalse();
        assertThat(cell(profile, SkillType.VOCABULARY, CefrLevel.B1).passed()).isTrue();
    }

    @Test
    void submitAdvancesBandOnlyThroughTheContiguousPassingSequence() {
        User teacher = userRepository.save(user("teacher", UserRole.TEACHER));
        User student = userRepository.save(user("student", UserRole.STUDENT));
        createSkillLevelBank(teacher, 3);
        PlacementAttemptResponse attempt = placementService.start(student);

        Map<String, Integer> correctByCell = new HashMap<>();
        correctByCell.put(cellKey(SkillType.GRAMMAR, CefrLevel.A1), 3);
        correctByCell.put(cellKey(SkillType.GRAMMAR, CefrLevel.A2), 2);
        correctByCell.put(cellKey(SkillType.GRAMMAR, CefrLevel.B1), 1);

        SubmitPlacementResponse response = placementService.submit(student, attempt.id(),
                requestWithCorrectCounts(attempt.id(), correctByCell));

        PlacementSkillProfileResponse profile = profile(response, SkillType.GRAMMAR);
        assertThat(profile.indicativeBand()).isEqualTo("A2");
        assertThat(profile.confidence()).isEqualTo("HIGH");
        assertThat(profile.cells()).extracting(PlacementCellResultResponse::cefrLevel)
                .containsExactly("A1", "A2", "B1", "B2", "C1", "C2");
        assertThat(profile.correctCount()).isEqualTo(6);
        assertThat(profile.totalCount()).isEqualTo(18);
        assertThat(cell(profile, SkillType.GRAMMAR, CefrLevel.A1).answeredCount()).isEqualTo(3);
        assertThat(cell(profile, SkillType.GRAMMAR, CefrLevel.B1).answeredCount()).isEqualTo(3);
    }

    @Test
    void submitReportsBelowA1AndUnansweredItemsAsIncorrect() {
        User teacher = userRepository.save(user("teacher", UserRole.TEACHER));
        User student = userRepository.save(user("student", UserRole.STUDENT));
        createSkillLevelBank(teacher, 3);
        PlacementAttemptResponse attempt = placementService.start(student);

        SubmitPlacementResponse response = placementService.submit(student, attempt.id(),
                new SubmitPlacementRequest(List.of()));

        assertThat(response.formatVersion()).isEqualTo(PlacementAttempt.FORMAT_VERSION_SKILL_LEVEL);
        assertThat(response.totalCorrect()).isZero();
        assertThat(response.totalItems()).isEqualTo(72);
        assertThat(response.scorePercent()).isZero();
        PlacementSkillProfileResponse profile = profile(response, SkillType.VOCABULARY);
        assertThat(profile.indicativeBand()).isEqualTo("BELOW_A1_OR_INSUFFICIENT_EVIDENCE");
        assertThat(profile.confidence()).isEqualTo("HIGH");
        assertThat(cell(profile, SkillType.VOCABULARY, CefrLevel.A1).correctCount()).isZero();
        assertThat(cell(profile, SkillType.VOCABULARY, CefrLevel.A1).totalCount()).isEqualTo(3);
        assertThat(cell(profile, SkillType.VOCABULARY, CefrLevel.A1).answeredCount()).isZero();
        assertThat(placementAttemptAnswerRepository.findByPlacementAttempt(
                placementAttemptRepository.findById(attempt.id()).orElseThrow())).hasSize(72);
    }

    @Test
    void submitReportsInsufficientEvidenceWhenARequiredCellIsAbsent() {
        User teacher = userRepository.save(user("teacher", UserRole.TEACHER));
        User student = userRepository.save(user("student", UserRole.STUDENT));
        createSkillLevelBank(teacher, 3);
        PlacementAttemptResponse attempt = placementService.start(student);
        List<PlacementAttemptQuestion> missingCell = attemptQuestions(attempt.id()).stream()
                .filter(item -> item.getSkill().equals("READING") && item.getCefrLevel() == CefrLevel.B2)
                .toList();
        placementAttemptQuestionRepository.deleteAll(missingCell);
        placementAttemptQuestionRepository.flush();

        SubmitPlacementResponse response = placementService.submit(student, attempt.id(),
                new SubmitPlacementRequest(List.of()));

        assertThat(response.totalItems()).isEqualTo(69);
        PlacementSkillProfileResponse profile = profile(response, SkillType.READING);
        assertThat(profile.indicativeBand()).isEqualTo("INSUFFICIENT_EVIDENCE");
        assertThat(profile.confidence()).isEqualTo("INSUFFICIENT_EVIDENCE");
        assertThat(cell(profile, SkillType.READING, CefrLevel.B2).totalCount()).isZero();
        assertThat(cell(profile, SkillType.READING, CefrLevel.B2).passed()).isFalse();
    }

    @Test
    void submitExcludesWritingAndReportsItAsNotAssessed() {
        User teacher = userRepository.save(user("teacher", UserRole.TEACHER));
        User student = userRepository.save(user("student", UserRole.STUDENT));
        createSkillLevelBank(teacher, 3);
        PlacementAttemptResponse attempt = placementService.start(student);

        SubmitPlacementResponse response = placementService.submit(student, attempt.id(),
                new SubmitPlacementRequest(List.of()));

        assertThat(response.writingStatus()).isEqualTo("NOT_ASSESSED");
        assertThat(response.skillProfiles()).extracting(PlacementSkillProfileResponse::skill)
                .containsExactly("VOCABULARY", "GRAMMAR", "READING", "LISTENING")
                .doesNotContain("WRITING");
    }

    @Test
    void submitGradesAgainstSnapshotsAfterSourceContentChanges() {
        User teacher = userRepository.save(user("teacher", UserRole.TEACHER));
        User student = userRepository.save(user("student", UserRole.STUDENT));
        createSkillLevelBank(teacher, 3);
        PlacementAttemptResponse attempt = placementService.start(student);
        PlacementAttemptQuestion snapshot = attemptQuestions(attempt.id()).getFirst();
        Question source = questionRepository.findById(snapshot.getQuestion().getId()).orElseThrow();
        source.setQuestionText("Edited source question");
        source.setCorrectAnswer("Edited source answer");
        source.getOptions().forEach(option -> {
            option.setOptionText("Edited source option " + option.getId());
            option.setCorrect(false);
        });
        questionRepository.saveAndFlush(source);

        SubmitPlacementResponse response = placementService.submit(student, attempt.id(),
                requestWithCorrectCounts(attempt.id(), allCellsCorrect()));

        assertThat(response.totalCorrect()).isEqualTo(72);
        assertThat(response.totalItems()).isEqualTo(72);
        assertThat(response.scorePercent()).isEqualTo(100);
    }

    @Test
    void submitPersistsSourceOptionIdentityAndRecordsSnapshotOptionIdentity() {
        User teacher = userRepository.save(user("teacher", UserRole.TEACHER));
        User student = userRepository.save(user("student", UserRole.STUDENT));
        createSkillLevelBank(teacher, 3);
        PlacementAttemptResponse attempt = placementService.start(student);

        SubmitPlacementResponse response = placementService.submit(student, attempt.id(),
                requestWithCorrectCounts(attempt.id(), allCellsCorrect()));
        assertThat(response.totalCorrect()).isEqualTo(72);

        PlacementAttempt entity = placementAttemptRepository.findById(attempt.id()).orElseThrow();
        PlacementAttemptQuestion snapshot = attemptQuestions(attempt.id()).getFirst();
        PlacementAttemptQuestionOption snapshotOption = snapshot.getOptions().stream()
                .filter(PlacementAttemptQuestionOption::isCorrect).findFirst().orElseThrow();
        PlacementAttemptAnswer answer = placementAttemptAnswerRepository.findByPlacementAttempt(entity).stream()
                .filter(saved -> saved.getQuestion().getId().equals(snapshot.getQuestion().getId()))
                .findFirst().orElseThrow();

        assertThat(answer.getSelectedOption()).isNotNull();
        assertThat(answer.getSelectedOption().getId()).isEqualTo(snapshotOption.getSourceOptionId());
        assertThat(answer.getSelectedOptionIdsJson())
                .contains("\"snapshotOptionId\":" + snapshotOption.getId());
    }

    @Test
    void submitRejectsUnknownFormatVersion() {
        User student = userRepository.save(user("student", UserRole.STUDENT));
        PlacementAttempt attempt = placementAttempt(student, PlacementAttemptStatus.IN_PROGRESS, Instant.now());
        attempt.setFormatVersion(99);
        attempt = placementAttemptRepository.saveAndFlush(attempt);

        PlacementAttempt unknownFormatAttempt = attempt;
        assertThatThrownBy(() -> placementService.submit(student, unknownFormatAttempt.getId(),
                new SubmitPlacementRequest(List.of())))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("format")
                .satisfies(error -> assertThat(((ApiException) error).getStatus())
                        .isEqualTo(HttpStatus.BAD_REQUEST));
        assertThat(placementAttemptAnswerRepository.findByPlacementAttempt(attempt)).isEmpty();
    }

    @Test
    void expiredSkillLevelAttemptExpiresInsteadOfFailingTheFormatGuard() {
        User teacher = userRepository.save(user("teacher", UserRole.TEACHER));
        User student = userRepository.save(user("student", UserRole.STUDENT));
        createSkillLevelBank(teacher, 3);
        PlacementAttemptResponse response = placementService.start(student);
        PlacementAttempt attempt = placementAttemptRepository.findById(response.id()).orElseThrow();
        attempt.setExpiresAt(Instant.now().minusSeconds(5));
        placementAttemptRepository.saveAndFlush(attempt);

        assertThatThrownBy(() -> placementService.submit(student, response.id(),
                new SubmitPlacementRequest(List.of())))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("expired");
        assertThat(placementAttemptRepository.findById(response.id()).orElseThrow().getStatus())
                .isEqualTo(PlacementAttemptStatus.EXPIRED);
    }

    @Test
    void legacyAttemptStillUsesLegacyScoringAndResponseShape() {
        User teacher = userRepository.save(user("teacher", UserRole.TEACHER));
        User student = userRepository.save(user("student", UserRole.STUDENT));
        Course course = courseRepository.save(course(teacher));
        Topic topic = topicRepository.save(topic(course));
        Lesson lesson = lessonRepository.save(lesson(topic));
        Question source = questionRepository.save(question(lesson, teacher));
        QuestionOption correct = questionOptionRepository.save(option(source, "A", true, 1));
        questionOptionRepository.save(option(source, "B", false, 2));
        Question writing = questionRepository.save(question(lesson, teacher));
        writing.setQuestionText("Write a short email");
        writing.setOrderIndex(2);
        Question writingSaved = questionRepository.save(writing);
        questionOptionRepository.save(option(writingSaved, "A", true, 1));
        questionOptionRepository.save(option(writingSaved, "B", false, 2));

        PlacementAttempt attempt = placementAttempt(student, PlacementAttemptStatus.IN_PROGRESS, Instant.now());
        attempt = placementAttemptRepository.save(attempt);
        placementAttemptQuestionRepository.save(placementAttemptQuestion(attempt, source, 1, "GRAMMAR"));
        placementAttemptQuestionRepository.save(placementAttemptQuestion(attempt, writingSaved, 2, "WRITING"));

        SubmitPlacementResponse response = placementService.submit(student, attempt.getId(),
                new SubmitPlacementRequest(List.of(
                        new SubmitPlacementAnswerRequest(source.getId(), null, correct.getId(), null))));

        assertThat(response.formatVersion()).isEqualTo(PlacementAttempt.FORMAT_VERSION_LEGACY);
        assertThat(response.status()).isEqualTo("SUBMITTED");
        assertThat(response.scorePercent()).isEqualTo(50);
        assertThat(response.skillStats()).hasSize(1);
        assertThat(response.skillStats().getFirst().skill()).isEqualTo("GRAMMAR");
        assertThat(response.totalCorrect()).isEqualTo(1);
        assertThat(response.totalItems()).isEqualTo(2);
        assertThat(response.skillProfiles()).isEmpty();
        assertThat(response.writingStatus()).isEqualTo("NOT_ASSESSED");
    }

    private Map<String, List<Question>> createSkillLevelBank(User teacher, int questionsPerCell) {
        Map<String, List<Question>> bank = new LinkedHashMap<>();
        for (SkillType skill : PLACEMENT_SKILLS) {
            Course course = courseRepository.save(course(teacher));
            Topic topic = topicRepository.save(topic(course));
            for (CefrLevel level : CefrLevel.values()) {
                Lesson lesson = lesson(topic);
                lesson.setSkillType(skill);
                lesson.setTitle(skill.name() + " " + level.name() + " placement");
                if (skill == SkillType.LISTENING) {
                    lesson.setAudioUrl("https://media.example/" + skill.name().toLowerCase()
                            + "/" + level.name().toLowerCase() + ".mp3");
                    lesson.setAudioPublicId("learne/listening-audio/" + skill.name().toLowerCase()
                            + "-" + level.name().toLowerCase());
                }
                Lesson savedLesson = lessonRepository.save(lesson);
                List<Question> cellQuestions = new ArrayList<>();
                for (int index = 1; index <= questionsPerCell; index++) {
                    Question question = question(savedLesson, teacher);
                    question.setSkillType(skill);
                    question.setCefrLevel(level);
                    question.setKnowledgePoint(skill.name() + "-" + level.name() + "-point-" + index);
                    question.setQuestionText(skill.name() + " " + level.name() + " question " + index);
                    question.setOrderIndex(index);
                    Question savedQuestion = questionRepository.save(question);
                    questionOptionRepository.save(option(savedQuestion, "Correct", true, 1));
                    questionOptionRepository.save(option(savedQuestion, "Wrong", false, 2));
                    cellQuestions.add(savedQuestion);
                }
                bank.put(cellKey(skill, level), cellQuestions);
            }
        }
        return bank;
    }

    private String cellKey(SkillType skill, CefrLevel level) {
        return skill.name() + "|" + level.name();
    }

    private List<PlacementAttemptQuestion> attemptQuestions(Long attemptId) {
        PlacementAttempt attempt = placementAttemptRepository.findById(attemptId).orElseThrow();
        return placementAttemptQuestionRepository.findByPlacementAttemptOrderBySequenceOrderAsc(attempt);
    }

    private Set<Long> sourceQuestionIds(Long attemptId) {
        return attemptQuestions(attemptId).stream().map(item -> item.getQuestion().getId())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private Map<String, Integer> allCellsCorrect() {
        Map<String, Integer> correctByCell = new HashMap<>();
        for (SkillType skill : PLACEMENT_SKILLS) {
            for (CefrLevel level : CefrLevel.values()) {
                correctByCell.put(cellKey(skill, level), 3);
            }
        }
        return correctByCell;
    }

    private SubmitPlacementRequest requestWithCorrectCounts(Long attemptId, Map<String, Integer> correctByCell) {
        Map<String, Integer> seenByCell = new HashMap<>();
        List<SubmitPlacementAnswerRequest> answers = new ArrayList<>();
        for (PlacementAttemptQuestion item : attemptQuestions(attemptId)) {
            SkillType skill = SkillType.valueOf(item.getSkill());
            String key = cellKey(skill, item.getCefrLevel());
            int ordinal = seenByCell.merge(key, 1, Integer::sum);
            boolean answerCorrect = ordinal <= correctByCell.getOrDefault(key, 0);
            Long optionId = item.getOptions().stream()
                    .filter(option -> option.isCorrect() == answerCorrect)
                    .findFirst().orElseThrow().getId();
            answers.add(new SubmitPlacementAnswerRequest(item.getId(),
                    answerCorrect ? item.getCorrectAnswer() : "wrong", optionId, null));
        }
        return new SubmitPlacementRequest(answers);
    }

    private PlacementSkillProfileResponse profile(SubmitPlacementResponse response, SkillType skill) {
        return response.skillProfiles().stream().filter(profile -> profile.skill().equals(skill.name()))
                .findFirst().orElseThrow();
    }

    private PlacementCellResultResponse cell(PlacementSkillProfileResponse profile, SkillType skill, CefrLevel level) {
        return profile.cells().stream()
                .filter(cell -> cell.skill().equals(skill.name()) && cell.cefrLevel().equals(level.name()))
                .findFirst().orElseThrow();
    }

    private User user(String label, UserRole role) {
        User user = new User();
        user.setEmail(label + "+" + UUID.randomUUID() + "@example.com");
        user.setPasswordHash("password-hash");
        user.setFullName(label + " user");
        user.setRole(role);
        return user;
    }

    private Course course(User teacher) {
        Course course = new Course();
        course.setTeacher(teacher);
        course.setName("English " + UUID.randomUUID());
        course.setType(CourseType.COMPREHENSIVE);
        course.setLevel("A1");
        course.setOrderIndex(1);
        course.setStatus(ContentStatus.APPROVED);
        return course;
    }

    private Topic topic(Course course) {
        Topic topic = new Topic();
        topic.setCourse(course);
        topic.setName("Basics");
        topic.setOrderIndex(1);
        return topic;
    }

    private Lesson lesson(Topic topic) {
        Lesson lesson = new Lesson();
        lesson.setTopic(topic);
        lesson.setTeacher(topic.getCourse().getTeacher());
        lesson.setTitle("Placement lesson");
        lesson.setContent("Placement content");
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
        question.setQuestionText("Choose the correct answer");
        question.setCorrectAnswer("A");
        question.setOrderIndex(1);
        question.setDifficulty("EASY");
        question.setXpReward(5);
        question.setStatus(ContentStatus.APPROVED);
        return question;
    }

    private Question placementQuestion(Lesson lesson, User teacher, SkillType skill, CefrLevel level) {
        Question question = question(lesson, teacher);
        question.setSkillType(skill);
        question.setCefrLevel(level);
        question.setKnowledgePoint("present simple");
        return question;
    }

    private QuestionOption option(Question question, boolean correct) {
        return option(question, correct ? "A" : "B", correct, 1);
    }

    private QuestionOption option(Question question, String text, boolean correct, int orderIndex) {
        QuestionOption option = new QuestionOption();
        option.setQuestion(question);
        option.setOptionText(text);
        option.setCorrect(correct);
        option.setOrderIndex(orderIndex);
        question.getOptions().add(option);
        return option;
    }

    private PlacementAttempt placementAttempt(User user, PlacementAttemptStatus status, Instant startedAt) {
        PlacementAttempt attempt = new PlacementAttempt();
        attempt.setUser(user);
        attempt.setStatus(status);
        attempt.setStartedAt(startedAt);
        attempt.setExpiresAt(startedAt.plusSeconds(1800));
        attempt.setScorePercent(80);
        return attempt;
    }

    private PlacementAttemptQuestion placementAttemptQuestion(PlacementAttempt attempt, Question question,
            int sequenceOrder, String skill) {
        PlacementAttemptQuestion attemptQuestion = new PlacementAttemptQuestion();
        attemptQuestion.setPlacementAttempt(attempt);
        attemptQuestion.setQuestion(question);
        attemptQuestion.setSequenceOrder(sequenceOrder);
        attemptQuestion.setSkill(skill);
        return attemptQuestion;
    }

    private PlacementAttemptAnswer placementAttemptAnswer(PlacementAttempt attempt, Question question,
            QuestionOption selectedOption) {
        PlacementAttemptAnswer answer = new PlacementAttemptAnswer();
        answer.setPlacementAttempt(attempt);
        answer.setQuestion(question);
        answer.setAnswerText("A");
        answer.setSelectedOption(selectedOption);
        answer.setSelectedOptionIdsJson("[" + selectedOption.getId() + "]");
        answer.setCorrect(true);
        answer.setScorePercent(100);
        answer.setFeedback("Correct");
        return answer;
    }

    private PlacementPreference placementPreference(User user) {
        PlacementPreference preference = new PlacementPreference();
        preference.setUser(user);
        preference.setSkippedAt(Instant.parse("2026-01-01T00:00:00Z"));
        return preference;
    }

    private CourseRecommendationPath recommendationPath(User user, LearningPathStatus status, Instant generatedAt) {
        CourseRecommendationPath path = new CourseRecommendationPath();
        path.setUser(user);
        path.setStatus(status);
        path.setWeaknessesJson("[\"grammar\"]");
        path.setSource(LearningPathSource.AI_SERVICE);
        path.setGeneratedAt(generatedAt);
        return path;
    }

    private CourseRecommendationItem recommendationItem(CourseRecommendationPath path, Course course, int sequenceOrder,
            String reason, BigDecimal score) {
        CourseRecommendationItem item = new CourseRecommendationItem();
        item.setPath(path);
        item.setCourse(course);
        item.setSequenceOrder(sequenceOrder);
        item.setReason(reason);
        item.setScore(score);
        return item;
    }
}
