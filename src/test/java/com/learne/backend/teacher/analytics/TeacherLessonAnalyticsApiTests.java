package com.learne.backend.teacher.analytics;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learne.backend.domain.auth.User;
import com.learne.backend.domain.auth.UserRepository;
import com.learne.backend.domain.auth.UserRole;
import com.learne.backend.testsupport.SubmissionHttpPostgresSupport;
import com.learne.backend.testsupport.TestDatabaseCleaner;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.cache.CacheManager;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@ActiveProfiles("test")
@AutoConfigureMockMvc
@SpringBootTest
class TeacherLessonAnalyticsApiTests extends SubmissionHttpPostgresSupport {
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private CacheManager cacheManager;
    @Autowired private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        TestDatabaseCleaner.clean(jdbcTemplate, cacheManager);
    }

    @Test
    void listAttemptsRequiresTeacherRoleAndOwnership() throws Exception {
        User owner = saveUser("owner@example.com", "Owner Teacher", UserRole.TEACHER);
        User otherTeacher = saveUser("other@example.com", "Other Teacher", UserRole.TEACHER);
        User student = saveUser("student@example.com", "Student User", UserRole.STUDENT);
        long courseId = seedCourse(owner.getId(), "Owned Course");
        long topicId = seedTopic(courseId);
        long lessonId = seedLesson(topicId, owner.getId(), false);

        mockMvc.perform(attemptsRequest(courseId, lessonId))
                .andExpect(status().isUnauthorized());

        String studentToken = loginAndGetAccessToken(student.getEmail());
        mockMvc.perform(attemptsRequest(courseId, lessonId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isForbidden());

        String otherToken = loginAndGetAccessToken(otherTeacher.getEmail());
        mockMvc.perform(attemptsRequest(courseId, lessonId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Course not found."));

        String ownerToken = loginAndGetAccessToken(owner.getEmail());
        mockMvc.perform(attemptsRequest(courseId, lessonId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lessonId").value(lessonId))
                .andExpect(jsonPath("$.totalAttempts").value(0))
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0))
                .andExpect(jsonPath("$.content", hasSize(0)));
    }

    @Test
    void listAttemptsGroupsStudentsAndReflectsFilters() throws Exception {
        User teacher = saveUser("group-teacher@example.com", "Group Teacher", UserRole.TEACHER);
        User alice = saveUser("alice@example.com", "Alice Nguyen", UserRole.STUDENT);
        User bob = saveUser("bob@example.com", "Bob Tran", UserRole.STUDENT);
        String token = loginAndGetAccessToken(teacher.getEmail());
        long courseId = seedCourse(teacher.getId(), "Grouping Course");
        long topicId = seedTopic(courseId);
        long lessonId = seedLesson(topicId, teacher.getId(), false);
        long aliceEnrollmentId = seedEnrollment(alice.getId(), courseId);
        long bobEnrollmentId = seedEnrollment(bob.getId(), courseId);

        long aliceFirst = seedAttempt(alice.getId(), aliceEnrollmentId, lessonId,
                Instant.parse("2026-12-01T10:00:00Z"), 30, 40, false, 0);
        long aliceSecond = seedAttempt(alice.getId(), aliceEnrollmentId, lessonId,
                Instant.parse("2026-12-02T10:00:00Z"), null, 80, true, 25);
        long aliceThird = seedAttempt(alice.getId(), aliceEnrollmentId, lessonId,
                Instant.parse("2026-12-03T10:00:00Z"), 45, 60, false, 0);
        long bobFirst = seedAttempt(bob.getId(), bobEnrollmentId, lessonId,
                Instant.parse("2026-12-02T12:00:00Z"), 12, 100, true, 50);

        mockMvc.perform(attemptsRequest(courseId, lessonId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lessonId").value(lessonId))
                .andExpect(jsonPath("$.totalAttempts").value(4))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].studentId").value(alice.getId()))
                .andExpect(jsonPath("$.content[0].fullName").value("Alice Nguyen"))
                .andExpect(jsonPath("$.content[0].email").value("alice@example.com"))
                .andExpect(jsonPath("$.content[0].attemptCount").value(3))
                .andExpect(jsonPath("$.content[0].bestScorePercent").value(80))
                .andExpect(jsonPath("$.content[0].latestScorePercent").value(60))
                .andExpect(jsonPath("$.content[0].latestPassed").value(false))
                .andExpect(jsonPath("$.content[0].latestSubmittedAt").value("2026-12-03T10:00:00Z"))
                .andExpect(jsonPath("$.content[0].attempts", hasSize(3)))
                .andExpect(jsonPath("$.content[0].attempts[0].attemptId").value(aliceThird))
                .andExpect(jsonPath("$.content[0].attempts[0].attemptNumber").value(3))
                .andExpect(jsonPath("$.content[0].attempts[0].durationSeconds").value(45))
                .andExpect(jsonPath("$.content[0].attempts[0].scorePercent").value(60))
                .andExpect(jsonPath("$.content[0].attempts[0].passed").value(false))
                .andExpect(jsonPath("$.content[0].attempts[1].attemptId").value(aliceSecond))
                .andExpect(jsonPath("$.content[0].attempts[1].attemptNumber").value(2))
                .andExpect(jsonPath("$.content[0].attempts[1].durationSeconds").value(nullValue()))
                .andExpect(jsonPath("$.content[0].attempts[1].scorePercent").value(80))
                .andExpect(jsonPath("$.content[0].attempts[1].passed").value(true))
                .andExpect(jsonPath("$.content[0].attempts[1].earnedXp").value(25))
                .andExpect(jsonPath("$.content[0].attempts[2].attemptId").value(aliceFirst))
                .andExpect(jsonPath("$.content[0].attempts[2].attemptNumber").value(1))
                .andExpect(jsonPath("$.content[0].attempts[2].durationSeconds").value(30))
                .andExpect(jsonPath("$.content[1].studentId").value(bob.getId()))
                .andExpect(jsonPath("$.content[1].attemptCount").value(1))
                .andExpect(jsonPath("$.content[1].bestScorePercent").value(100))
                .andExpect(jsonPath("$.content[1].latestScorePercent").value(100))
                .andExpect(jsonPath("$.content[1].latestPassed").value(true))
                .andExpect(jsonPath("$.content[1].latestSubmittedAt").value("2026-12-02T12:00:00Z"))
                .andExpect(jsonPath("$.content[1].attempts[0].attemptId").value(bobFirst))
                .andExpect(jsonPath("$.content[1].attempts[0].attemptNumber").value(1))
                .andExpect(jsonPath("$.content[1].attempts[0].durationSeconds").value(12));

        mockMvc.perform(attemptsRequest(courseId, lessonId)
                        .param("result", "FAILED")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAttempts").value(2))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].studentId").value(alice.getId()))
                .andExpect(jsonPath("$.content[0].attemptCount").value(2))
                .andExpect(jsonPath("$.content[0].bestScorePercent").value(60))
                .andExpect(jsonPath("$.content[0].latestScorePercent").value(60))
                .andExpect(jsonPath("$.content[0].latestPassed").value(false))
                .andExpect(jsonPath("$.content[0].attempts", hasSize(2)))
                .andExpect(jsonPath("$.content[0].attempts[0].attemptId").value(aliceThird))
                .andExpect(jsonPath("$.content[0].attempts[0].attemptNumber").value(3))
                .andExpect(jsonPath("$.content[0].attempts[1].attemptId").value(aliceFirst))
                .andExpect(jsonPath("$.content[0].attempts[1].attemptNumber").value(1));

        mockMvc.perform(attemptsRequest(courseId, lessonId)
                        .param("from", "2026-12-02")
                        .param("to", "2026-12-02")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAttempts").value(2))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].studentId").value(bob.getId()))
                .andExpect(jsonPath("$.content[0].attemptCount").value(1))
                .andExpect(jsonPath("$.content[1].studentId").value(alice.getId()))
                .andExpect(jsonPath("$.content[1].attemptCount").value(1))
                .andExpect(jsonPath("$.content[1].attempts[0].attemptId").value(aliceSecond))
                .andExpect(jsonPath("$.content[1].attempts[0].attemptNumber").value(2))
                .andExpect(jsonPath("$.content[1].attempts[0].durationSeconds").value(nullValue()));
    }

    @Test
    void searchByNameAndEmailIsLiteralAndBounded() throws Exception {
        User teacher = saveUser("search-teacher@example.com", "Search Teacher", UserRole.TEACHER);
        String token = loginAndGetAccessToken(teacher.getEmail());
        long courseId = seedCourse(teacher.getId(), "Search Course");
        long topicId = seedTopic(courseId);
        long lessonId = seedLesson(topicId, teacher.getId(), false);

        String longName = "a".repeat(100);
        seedStudentWithAttempt(courseId, lessonId, "Normal Learner", "normal@example.com", "2026-12-01T10:00:00Z");
        seedStudentWithAttempt(courseId, lessonId, "Percent 100% Student", "percent@example.com", "2026-12-02T10:00:00Z");
        seedStudentWithAttempt(courseId, lessonId, "Underscore_User", "underscore@example.com", "2026-12-03T10:00:00Z");
        seedStudentWithAttempt(courseId, lessonId, "Bang! User", "bang@example.com", "2026-12-04T10:00:00Z");
        seedStudentWithAttempt(courseId, lessonId, longName, "long@example.com", "2026-12-05T10:00:00Z");

        mockMvc.perform(attemptsRequest(courseId, lessonId)
                        .param("q", "NORMAL")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].email").value("normal@example.com"));

        mockMvc.perform(attemptsRequest(courseId, lessonId)
                        .param("q", "UNDERSCORE@")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].email").value("underscore@example.com"));

        mockMvc.perform(attemptsRequest(courseId, lessonId)
                        .param("q", "%")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].fullName").value("Percent 100% Student"));

        mockMvc.perform(attemptsRequest(courseId, lessonId)
                        .param("q", "_")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].fullName").value("Underscore_User"));

        mockMvc.perform(attemptsRequest(courseId, lessonId)
                        .param("q", "!")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].fullName").value("Bang! User"));

        mockMvc.perform(attemptsRequest(courseId, lessonId)
                        .param("q", "a".repeat(101))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].fullName").value(longName));

        mockMvc.perform(attemptsRequest(courseId, lessonId)
                        .param("q", "   ")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.content", hasSize(5)));
    }

    @Test
    void dateRangeUsesInclusiveHoChiMinhDays() throws Exception {
        User teacher = saveUser("date-teacher@example.com", "Date Teacher", UserRole.TEACHER);
        User student = saveUser("date-student@example.com", "Date Student", UserRole.STUDENT);
        String token = loginAndGetAccessToken(teacher.getEmail());
        long courseId = seedCourse(teacher.getId(), "Date Course");
        long topicId = seedTopic(courseId);
        long lessonId = seedLesson(topicId, teacher.getId(), false);
        long enrollmentId = seedEnrollment(student.getId(), courseId);

        long first = seedAttempt(student.getId(), enrollmentId, lessonId,
                Instant.parse("2026-12-17T16:59:59Z"), 10, 50, false, 0);
        long second = seedAttempt(student.getId(), enrollmentId, lessonId,
                Instant.parse("2026-12-17T17:00:00Z"), 20, 100, true, 25);

        mockMvc.perform(attemptsRequest(courseId, lessonId)
                        .param("from", "2026-12-18")
                        .param("to", "2026-12-18")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAttempts").value(1))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].attempts", hasSize(1)))
                .andExpect(jsonPath("$.content[0].attempts[0].attemptId").value(second))
                .andExpect(jsonPath("$.content[0].attempts[0].attemptNumber").value(2))
                .andExpect(jsonPath("$.content[0].attempts[0].submittedAt").value("2026-12-17T17:00:00Z"));

        mockMvc.perform(attemptsRequest(courseId, lessonId)
                        .param("from", "2026-12-17")
                        .param("to", "2026-12-17")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAttempts").value(1))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].attempts", hasSize(1)))
                .andExpect(jsonPath("$.content[0].attempts[0].attemptId").value(first))
                .andExpect(jsonPath("$.content[0].attempts[0].attemptNumber").value(1))
                .andExpect(jsonPath("$.content[0].attempts[0].submittedAt").value("2026-12-17T16:59:59Z"));

        mockMvc.perform(attemptsRequest(courseId, lessonId)
                        .param("from", "2026-12-19")
                        .param("to", "2026-12-18")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid date range."));

        mockMvc.perform(attemptsRequest(courseId, lessonId)
                        .param("from", "not-a-date")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void resultFilterPaginationAndEmptyContract() throws Exception {
        User teacher = saveUser("page-teacher@example.com", "Page Teacher", UserRole.TEACHER);
        User firstStudent = saveUser("page-first@example.com", "Page First", UserRole.STUDENT);
        User secondStudent = saveUser("page-second@example.com", "Page Second", UserRole.STUDENT);
        User thirdStudent = saveUser("page-third@example.com", "Page Third", UserRole.STUDENT);
        String token = loginAndGetAccessToken(teacher.getEmail());
        long courseId = seedCourse(teacher.getId(), "Paging Course");
        long topicId = seedTopic(courseId);
        long lessonId = seedLesson(topicId, teacher.getId(), false);
        long firstEnrollment = seedEnrollment(firstStudent.getId(), courseId);
        long secondEnrollment = seedEnrollment(secondStudent.getId(), courseId);
        long thirdEnrollment = seedEnrollment(thirdStudent.getId(), courseId);

        seedAttempt(firstStudent.getId(), firstEnrollment, lessonId,
                Instant.parse("2026-12-03T10:00:00Z"), 30, 90, true, 20);
        seedAttempt(secondStudent.getId(), secondEnrollment, lessonId,
                Instant.parse("2026-12-02T10:00:00Z"), 25, 30, false, 0);
        seedAttempt(thirdStudent.getId(), thirdEnrollment, lessonId,
                Instant.parse("2026-12-01T10:00:00Z"), 20, 70, true, 10);

        mockMvc.perform(attemptsRequest(courseId, lessonId)
                        .param("result", "PASSED")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAttempts").value(2))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].studentId").value(firstStudent.getId()))
                .andExpect(jsonPath("$.content[1].studentId").value(thirdStudent.getId()));

        mockMvc.perform(attemptsRequest(courseId, lessonId)
                        .param("result", "FAILED")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAttempts").value(1))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].studentId").value(secondStudent.getId()));

        mockMvc.perform(attemptsRequest(courseId, lessonId)
                        .param("result", "passed")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAttempts").value(2))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].studentId").value(firstStudent.getId()))
                .andExpect(jsonPath("$.content[1].studentId").value(thirdStudent.getId()));

        mockMvc.perform(attemptsRequest(courseId, lessonId)
                        .param("result", "failed")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAttempts").value(1))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].studentId").value(secondStudent.getId()));

        mockMvc.perform(attemptsRequest(courseId, lessonId)
                        .param("result", "all")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAttempts").value(3))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content", hasSize(3)));

        mockMvc.perform(attemptsRequest(courseId, lessonId)
                        .param("result", "   ")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAttempts").value(3))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content", hasSize(3)));

        mockMvc.perform(attemptsRequest(courseId, lessonId)
                        .param("result", "MAYBE")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid result filter."));

        mockMvc.perform(attemptsRequest(courseId, lessonId)
                        .param("page", "0")
                        .param("size", "2")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content", hasSize(2)));

        mockMvc.perform(attemptsRequest(courseId, lessonId)
                        .param("page", "1")
                        .param("size", "2")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].studentId").value(thirdStudent.getId()));

        mockMvc.perform(attemptsRequest(courseId, lessonId)
                        .param("page", "-5")
                        .param("size", "2")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.content", hasSize(2)));

        mockMvc.perform(attemptsRequest(courseId, lessonId)
                        .param("size", "0")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(1))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.content", hasSize(1)));

        mockMvc.perform(attemptsRequest(courseId, lessonId)
                        .param("size", "1000")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(100))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.content", hasSize(3)));

        mockMvc.perform(attemptsRequest(courseId, lessonId)
                        .param("q", "no-such-student")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lessonId").value(lessonId))
                .andExpect(jsonPath("$.totalAttempts").value(0))
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0))
                .andExpect(jsonPath("$.content", hasSize(0)));
    }

    @Test
    void revisionContextResolvesSourceLessonAndRejectsStaleOrPlacement() throws Exception {
        User teacher = saveUser("revision-teacher@example.com", "Revision Teacher", UserRole.TEACHER);
        User student = saveUser("revision-student@example.com", "Revision Student", UserRole.STUDENT);
        String token = loginAndGetAccessToken(teacher.getEmail());
        long courseId = seedCourse(teacher.getId(), "Revision Course");
        long topicId = seedTopic(courseId);
        long liveLessonId = seedLesson(topicId, teacher.getId(), false);
        long enrollmentId = seedEnrollment(student.getId(), courseId);
        seedAttempt(student.getId(), enrollmentId, liveLessonId,
                Instant.parse("2026-12-01T10:00:00Z"), 30, 40, false, 0);
        seedAttempt(student.getId(), enrollmentId, liveLessonId,
                Instant.parse("2026-12-02T10:00:00Z"), 35, 90, true, 25);

        long oldRevisionId = seedCourseRevision(courseId, teacher.getId(), 2, "APPROVED");
        long oldTopicRevisionId = seedTopicRevision(oldRevisionId, topicId);
        long staleLessonRevisionId = seedLessonRevision(oldTopicRevisionId, teacher.getId(),
                liveLessonId, "Stale Lesson", false);

        long editRevisionId = seedCourseRevision(courseId, teacher.getId(), 3, "DRAFT");
        long editTopicRevisionId = seedTopicRevision(editRevisionId, topicId);
        long sourcedLessonRevisionId = seedLessonRevision(editTopicRevisionId, teacher.getId(),
                liveLessonId, "Edited Live Lesson", false);
        long revisionOnlyLessonRevisionId = seedLessonRevision(editTopicRevisionId, teacher.getId(),
                null, "Revision Only Lesson", false);
        long placementLessonRevisionId = seedLessonRevision(editTopicRevisionId, teacher.getId(),
                liveLessonId, "Placement Lesson", true);

        long otherCourseId = seedCourse(teacher.getId(), "Other Course");
        long otherRevisionId = seedCourseRevision(otherCourseId, teacher.getId(), 2, "DRAFT");
        long otherTopicRevisionId = seedTopicRevision(otherRevisionId, null);
        long otherLessonRevisionId = seedLessonRevision(otherTopicRevisionId, teacher.getId(),
                null, "Other Lesson", false);

        long livePlacementLessonId = seedLesson(topicId, teacher.getId(), true);

        mockMvc.perform(attemptsRequest(courseId, sourcedLessonRevisionId)
                        .param("revisionId", String.valueOf(editRevisionId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lessonId").value(liveLessonId))
                .andExpect(jsonPath("$.totalAttempts").value(2))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].attemptCount").value(2))
                .andExpect(jsonPath("$.content[0].bestScorePercent").value(90))
                .andExpect(jsonPath("$.content[0].latestScorePercent").value(90))
                .andExpect(jsonPath("$.content[0].latestPassed").value(true));

        mockMvc.perform(attemptsRequest(courseId, revisionOnlyLessonRevisionId)
                        .param("revisionId", String.valueOf(editRevisionId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lessonId").value(nullValue()))
                .andExpect(jsonPath("$.totalAttempts").value(0))
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0))
                .andExpect(jsonPath("$.content", hasSize(0)));

        mockMvc.perform(attemptsRequest(courseId, placementLessonRevisionId)
                        .param("revisionId", String.valueOf(editRevisionId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Lesson not found."));

        mockMvc.perform(attemptsRequest(courseId, staleLessonRevisionId)
                        .param("revisionId", String.valueOf(editRevisionId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Lesson not found."));

        mockMvc.perform(attemptsRequest(courseId, liveLessonId)
                        .param("revisionId", String.valueOf(editRevisionId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Lesson not found."));

        mockMvc.perform(attemptsRequest(courseId, otherLessonRevisionId)
                        .param("revisionId", String.valueOf(otherRevisionId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Lesson not found."));

        mockMvc.perform(attemptsRequest(courseId, livePlacementLessonId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Lesson not found."));
    }

    @Test
    void attemptDetailReturnsFullOrderedAnswersForOwnerOnly() throws Exception {
        User teacher = saveUser("detail-teacher@example.com", "Detail Teacher", UserRole.TEACHER);
        User otherTeacher = saveUser("detail-other@example.com", "Detail Other", UserRole.TEACHER);
        User student = saveUser("detail-student@example.com", "Detail Student", UserRole.STUDENT);
        User otherStudent = saveUser("detail-other-student@example.com", "Other Detail Student", UserRole.STUDENT);
        String teacherToken = loginAndGetAccessToken(teacher.getEmail());
        String otherTeacherToken = loginAndGetAccessToken(otherTeacher.getEmail());
        String studentToken = loginAndGetAccessToken(student.getEmail());
        long courseId = seedCourse(teacher.getId(), "Detail Course");
        long topicId = seedTopic(courseId);
        long lessonId = seedLesson(topicId, teacher.getId(), false);
        long enrollmentId = seedEnrollment(student.getId(), courseId);
        long otherEnrollmentId = seedEnrollment(otherStudent.getId(), courseId);

        seedAttempt(student.getId(), enrollmentId, lessonId,
                Instant.parse("2026-12-01T10:00:00Z"), 20, 30, false, 0);
        seedAttempt(otherStudent.getId(), otherEnrollmentId, lessonId,
                Instant.parse("2026-12-02T09:00:00Z"), 25, 90, true, 10);
        long attemptId = seedAttempt(student.getId(), enrollmentId, lessonId,
                Instant.parse("2026-12-02T10:00:00Z"), 42, 40, false, 0);

        long textQuestionId = seedQuestion(lessonId, teacher.getId(), "FILL_BLANK",
                "Type hello", 1, "hello", "Text explanation");
        long optionQuestionId = seedQuestion(lessonId, teacher.getId(), "MULTIPLE_CHOICE",
                "Pick the correct option", 2, "stale answer key", "Option explanation");
        long wrongOptionId = seedOption(optionQuestionId, "Wrong option", false, 1);
        long correctOptionId = seedOption(optionQuestionId, "Correct option", true, 2);
        long trueFalseQuestionId = seedQuestion(lessonId, teacher.getId(), "TRUE_FALSE",
                "The sky is blue", 3, "stale true false key", "True false explanation");
        seedOption(trueFalseQuestionId, "False", false, 1);
        long trueOptionId = seedOption(trueFalseQuestionId, "True", true, 2);

        seedAnswer(attemptId, textQuestionId, "helo", null, false, 0, 0,
                "EXACT_MATCH", "Try again");
        seedAnswer(attemptId, optionQuestionId, null, wrongOptionId, false, 25, 5,
                "OPTION_MATCH", "Review options");
        seedAnswer(attemptId, trueFalseQuestionId, null, trueOptionId, true, 100, 10,
                "OPTION_MATCH", "Well done");

        mockMvc.perform(attemptDetailRequest(attemptId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.attemptId").value(attemptId))
                .andExpect(jsonPath("$.lessonId").value(lessonId))
                .andExpect(jsonPath("$.studentId").value(student.getId()))
                .andExpect(jsonPath("$.studentFullName").value("Detail Student"))
                .andExpect(jsonPath("$.studentEmail").value("detail-student@example.com"))
                .andExpect(jsonPath("$.attemptNumber").value(2))
                .andExpect(jsonPath("$.submittedAt").value("2026-12-02T10:00:00Z"))
                .andExpect(jsonPath("$.durationSeconds").value(42))
                .andExpect(jsonPath("$.scorePercent").value(40))
                .andExpect(jsonPath("$.passed").value(false))
                .andExpect(jsonPath("$.earnedXp").value(0))
                .andExpect(jsonPath("$.answers", hasSize(3)))
                .andExpect(jsonPath("$.answers[0].questionId").value(textQuestionId))
                .andExpect(jsonPath("$.answers[0].type").value("FILL_BLANK"))
                .andExpect(jsonPath("$.answers[0].questionText").value("Type hello"))
                .andExpect(jsonPath("$.answers[0].answerText").value("helo"))
                .andExpect(jsonPath("$.answers[0].selectedOptionId").value(nullValue()))
                .andExpect(jsonPath("$.answers[0].selectedOptionText").value(nullValue()))
                .andExpect(jsonPath("$.answers[0].correct").value(false))
                .andExpect(jsonPath("$.answers[0].scorePercent").value(0))
                .andExpect(jsonPath("$.answers[0].earnedXp").value(0))
                .andExpect(jsonPath("$.answers[0].feedback").value("Try again"))
                .andExpect(jsonPath("$.answers[0].correctAnswer").value("hello"))
                .andExpect(jsonPath("$.answers[0].correctOptionId").value(nullValue()))
                .andExpect(jsonPath("$.answers[0].correctOptionText").value(nullValue()))
                .andExpect(jsonPath("$.answers[0].explanation").value("Text explanation"))
                .andExpect(jsonPath("$.answers[1].questionId").value(optionQuestionId))
                .andExpect(jsonPath("$.answers[1].type").value("MULTIPLE_CHOICE"))
                .andExpect(jsonPath("$.answers[1].questionText").value("Pick the correct option"))
                .andExpect(jsonPath("$.answers[1].answerText").value(nullValue()))
                .andExpect(jsonPath("$.answers[1].selectedOptionId").value(wrongOptionId))
                .andExpect(jsonPath("$.answers[1].selectedOptionText").value("Wrong option"))
                .andExpect(jsonPath("$.answers[1].correct").value(false))
                .andExpect(jsonPath("$.answers[1].scorePercent").value(25))
                .andExpect(jsonPath("$.answers[1].earnedXp").value(5))
                .andExpect(jsonPath("$.answers[1].feedback").value("Review options"))
                .andExpect(jsonPath("$.answers[1].correctAnswer").value(nullValue()))
                .andExpect(jsonPath("$.answers[1].correctOptionId").value(correctOptionId))
                .andExpect(jsonPath("$.answers[1].correctOptionText").value("Correct option"))
                .andExpect(jsonPath("$.answers[1].explanation").value("Option explanation"))
                .andExpect(jsonPath("$.answers[2].questionId").value(trueFalseQuestionId))
                .andExpect(jsonPath("$.answers[2].type").value("TRUE_FALSE"))
                .andExpect(jsonPath("$.answers[2].selectedOptionId").value(trueOptionId))
                .andExpect(jsonPath("$.answers[2].selectedOptionText").value("True"))
                .andExpect(jsonPath("$.answers[2].correct").value(true))
                .andExpect(jsonPath("$.answers[2].scorePercent").value(100))
                .andExpect(jsonPath("$.answers[2].earnedXp").value(10))
                .andExpect(jsonPath("$.answers[2].feedback").value("Well done"))
                .andExpect(jsonPath("$.answers[2].correctAnswer").value(nullValue()))
                .andExpect(jsonPath("$.answers[2].correctOptionId").value(trueOptionId))
                .andExpect(jsonPath("$.answers[2].correctOptionText").value("True"))
                .andExpect(jsonPath("$.answers[2].explanation").value("True false explanation"));

        mockMvc.perform(attemptDetailRequest(attemptId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherTeacherToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Quiz attempt not found."));

        mockMvc.perform(attemptDetailRequest(attemptId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(attemptDetailRequest(attemptId))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void attemptDetailRejectsPlacementAttemptAndMissingAttempt() throws Exception {
        User teacher = saveUser("detail-placement@example.com", "Placement Teacher", UserRole.TEACHER);
        User student = saveUser("detail-placement-student@example.com", "Placement Student", UserRole.STUDENT);
        String token = loginAndGetAccessToken(teacher.getEmail());
        long courseId = seedCourse(teacher.getId(), "Placement Detail Course");
        long topicId = seedTopic(courseId);
        long placementLessonId = seedLesson(topicId, teacher.getId(), true);
        long enrollmentId = seedEnrollment(student.getId(), courseId);
        long placementAttemptId = seedAttempt(student.getId(), enrollmentId, placementLessonId,
                Instant.parse("2026-12-01T10:00:00Z"), 10, 0, false, 0);

        mockMvc.perform(attemptDetailRequest(placementAttemptId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Quiz attempt not found."));

        mockMvc.perform(attemptDetailRequest(999999999L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Quiz attempt not found."));
    }

    private MockHttpServletRequestBuilder attemptsRequest(long courseId, long lessonId) {
        return get("/api/teacher/courses/%d/lessons/%d/attempts".formatted(courseId, lessonId));
    }

    private MockHttpServletRequestBuilder attemptDetailRequest(long attemptId) {
        return get("/api/teacher/quiz-attempts/%d".formatted(attemptId));
    }

    private void seedStudentWithAttempt(long courseId, long lessonId, String fullName, String email,
                                        String submittedAt) {
        User student = saveUser(email, fullName, UserRole.STUDENT);
        long enrollmentId = seedEnrollment(student.getId(), courseId);
        seedAttempt(student.getId(), enrollmentId, lessonId, Instant.parse(submittedAt),
                10, 80, true, 10);
    }

    private User saveUser(String email, String fullName, UserRole role) {
        User user = new User();
        user.setEmail(email);
        user.setFullName(fullName);
        user.setPasswordHash(passwordEncoder.encode("Password123"));
        user.setRole(role);
        user.setActive(true);
        user.setLocked(false);
        user.setMustChangePassword(false);
        return userRepository.save(user);
    }

    private long seedCourse(long teacherId, String name) {
        return jdbcTemplate.queryForObject("""
                insert into courses (teacher_id, name, description, type, level, order_index, status, published_at)
                values (?, ?, 'Analytics course', 'COMPREHENSIVE', 'A1', 1, 'APPROVED', current_timestamp)
                returning id
                """, Long.class, teacherId, name);
    }

    private long seedTopic(long courseId) {
        return jdbcTemplate.queryForObject("""
                insert into topics (course_id, name, description, order_index)
                values (?, 'Analytics Topic', 'Analytics topic', 1)
                returning id
                """, Long.class, courseId);
    }

    private long seedLesson(long topicId, long teacherId, boolean placementTest) {
        return jdbcTemplate.queryForObject("""
                insert into lessons (topic_id, teacher_id, title, description, content, skill_type,
                                     order_index, xp_reward, is_locked, is_placement_test, status, published_at)
                values (?, ?, 'Analytics Lesson', 'Analytics lesson', 'Content', 'GRAMMAR',
                        1, 20, false, ?, 'APPROVED', current_timestamp)
                returning id
                """, Long.class, topicId, teacherId, placementTest);
    }

    private long seedEnrollment(long studentId, long courseId) {
        return jdbcTemplate.queryForObject("""
                insert into course_enrollments (user_id, course_id, status)
                values (?, ?, 'ACTIVE')
                returning id
                """, Long.class, studentId, courseId);
    }

    private long seedAttempt(long studentId, long enrollmentId, long lessonId, Instant submittedAt,
                             Integer durationSeconds, int scorePercent, boolean passed, int earnedXp) {
        return jdbcTemplate.queryForObject("""
                insert into quiz_attempts (user_id, course_enrollment_id, lesson_id, status,
                                           score_percent, earned_xp, passed, submitted_at, duration_seconds)
                values (?, ?, ?, 'SUBMITTED', ?, ?, ?, ?, ?)
                returning id
                """, Long.class, studentId, enrollmentId, lessonId, scorePercent, earnedXp, passed,
                LocalDateTime.ofInstant(submittedAt, ZoneOffset.UTC), durationSeconds);
    }

    private long seedQuestion(long lessonId, long teacherId, String type, String questionText,
                              int orderIndex, String correctAnswer, String explanation) {
        return jdbcTemplate.queryForObject("""
                insert into questions (lesson_id, teacher_id, type, question_text, correct_answer,
                                       explanation, order_index, xp_reward, status)
                values (?, ?, ?, ?, ?, ?, ?, 10, 'APPROVED')
                returning id
                """, Long.class, lessonId, teacherId, type, questionText, correctAnswer,
                explanation, orderIndex);
    }

    private long seedOption(long questionId, String optionText, boolean correct, int orderIndex) {
        return jdbcTemplate.queryForObject("""
                insert into question_options (question_id, option_text, is_correct, order_index, is_active)
                values (?, ?, ?, ?, true)
                returning id
                """, Long.class, questionId, optionText, correct, orderIndex);
    }

    private long seedAnswer(long attemptId, long questionId, String answerText, Long selectedOptionId,
                            boolean correct, int scorePercent, int earnedXp, String gradingMethod,
                            String feedback) {
        return jdbcTemplate.queryForObject("""
                insert into question_answers (quiz_attempt_id, question_id, answer_text, selected_option_id,
                                              correct, score_percent, earned_xp, grading_method, feedback)
                values (?, ?, cast(? as text), cast(? as bigint), ?, ?, ?, ?, ?)
                returning id
                """, Long.class, attemptId, questionId, answerText, selectedOptionId, correct,
                scorePercent, earnedXp, gradingMethod, feedback);
    }

    private long seedCourseRevision(long courseId, long teacherId, int revisionNumber, String status) {
        return jdbcTemplate.queryForObject("""
                insert into course_revisions (course_id, teacher_id, revision_number, status, name,
                                              description, type, level, order_index)
                values (?, ?, ?, ?, 'Analytics Course', 'Analytics course', 'COMPREHENSIVE', 'A1', 1)
                returning id
                """, Long.class, courseId, teacherId, revisionNumber, status);
    }

    private long seedTopicRevision(long revisionId, Long sourceTopicId) {
        return jdbcTemplate.queryForObject("""
                insert into topic_revisions (revision_id, source_topic_id, name, description, order_index)
                values (?, ?, 'Analytics Topic', 'Analytics topic', 1)
                returning id
                """, Long.class, revisionId, sourceTopicId);
    }

    private long seedLessonRevision(long topicRevisionId, long teacherId, Long sourceLessonId,
                                    String title, boolean placementTest) {
        return jdbcTemplate.queryForObject("""
                insert into lesson_revisions (topic_revision_id, source_lesson_id, teacher_id, title,
                                              description, content, skill_type, order_index, xp_reward,
                                              is_placement_test)
                values (?, ?, ?, ?, 'Analytics lesson', 'Content', 'GRAMMAR', 1, 20, ?)
                returning id
                """, Long.class, topicRevisionId, sourceLessonId, teacherId, title, placementTest);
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
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return body.get("accessToken").asText();
    }
}
