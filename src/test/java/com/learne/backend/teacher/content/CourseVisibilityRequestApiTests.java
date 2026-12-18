package com.learne.backend.teacher.content;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
import java.sql.Timestamp;
import java.time.Instant;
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
@SpringBootTest(properties = "app.cache.invalidation-outbox.fixed-delay=3600000")
class CourseVisibilityRequestApiTests extends SubmissionHttpPostgresSupport {
    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        TestDatabaseCleaner.clean(jdbc);
    }

    @Test
    void createsHideRequestForApprovedCourseAndKeepsItVisible() throws Exception {
        User teacher = saveUser("visibility-hide@example.com", UserRole.TEACHER);
        String teacherToken = loginAndGetAccessToken(teacher.getEmail());
        long courseId = insertCourse(teacher, "APPROVED", true);

        mockMvc.perform(post("/api/teacher/content/courses/{id}/visibility-requests", courseId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"HIDE","reason":"  Retired course  "}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.courseId").value(courseId))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.type").value("HIDE"))
                .andExpect(jsonPath("$.reason").value("Retired course"))
                .andExpect(jsonPath("$.requestedAt").exists());

        assertThat(jdbc.queryForObject("select status from courses where id=?", String.class, courseId))
                .isEqualTo("APPROVED");
    }

    @Test
    void rejectsHideRequestForDraftCourse() throws Exception {
        User teacher = saveUser("visibility-draft@example.com", UserRole.TEACHER);
        String teacherToken = loginAndGetAccessToken(teacher.getEmail());
        long courseId = insertCourse(teacher, "DRAFT", false);

        mockMvc.perform(post("/api/teacher/content/courses/{id}/visibility-requests", courseId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"HIDE","reason":"Not ready"}
                                """))
                .andExpect(status().isBadRequest());

        assertThat(jdbc.queryForObject(
                "select count(*) from course_visibility_requests where course_id=?", Integer.class, courseId))
                .isZero();
    }

    @Test
    void createsShowRequestOnlyForHiddenCourse() throws Exception {
        User teacher = saveUser("visibility-show@example.com", UserRole.TEACHER);
        String teacherToken = loginAndGetAccessToken(teacher.getEmail());
        long approvedCourseId = insertCourse(teacher, "APPROVED", true);

        mockMvc.perform(post("/api/teacher/content/courses/{id}/visibility-requests", approvedCourseId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"SHOW","reason":"Wrong state"}
                                """))
                .andExpect(status().isBadRequest());

        jdbc.update("update courses set status='HIDDEN' where id=?", approvedCourseId);

        mockMvc.perform(post("/api/teacher/content/courses/{id}/visibility-requests", approvedCourseId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"SHOW","reason":"Offering it again"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.type").value("SHOW"));

        assertThat(jdbc.queryForObject("select status from courses where id=?", String.class, approvedCourseId))
                .isEqualTo("HIDDEN");
    }

    @Test
    void rejectsBlankReason() throws Exception {
        User teacher = saveUser("visibility-blank@example.com", UserRole.TEACHER);
        String teacherToken = loginAndGetAccessToken(teacher.getEmail());
        long courseId = insertCourse(teacher, "APPROVED", true);

        mockMvc.perform(post("/api/teacher/content/courses/{id}/visibility-requests", courseId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"HIDE","reason":"   "}
                                """))
                .andExpect(status().isBadRequest());

        assertThat(jdbc.queryForObject(
                "select count(*) from course_visibility_requests where course_id=?", Integer.class, courseId))
                .isZero();
    }

    @Test
    void rejectsDuplicatePendingRequestWithConflict() throws Exception {
        User teacher = saveUser("visibility-duplicate@example.com", UserRole.TEACHER);
        String teacherToken = loginAndGetAccessToken(teacher.getEmail());
        long courseId = insertCourse(teacher, "APPROVED", true);

        createRequest(teacherToken, courseId, "HIDE", "Retired course");

        mockMvc.perform(post("/api/teacher/content/courses/{id}/visibility-requests", courseId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"HIDE","reason":"Retired again"}
                                """))
                .andExpect(status().isConflict());

        assertThat(jdbc.queryForObject(
                "select count(*) from course_visibility_requests where course_id=?", Integer.class, courseId))
                .isOne();
    }

    @Test
    void cancelsOwnPendingRequest() throws Exception {
        User teacher = saveUser("visibility-cancel@example.com", UserRole.TEACHER);
        String teacherToken = loginAndGetAccessToken(teacher.getEmail());
        long courseId = insertCourse(teacher, "APPROVED", true);
        long requestId = createRequest(teacherToken, courseId, "HIDE", "Retired course");

        mockMvc.perform(delete("/api/teacher/content/courses/{id}/visibility-requests/{requestId}",
                        courseId, requestId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(requestId))
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        assertThat(jdbc.queryForObject(
                "select status from course_visibility_requests where id=?", String.class, requestId))
                .isEqualTo("CANCELLED");
    }

    @Test
    void rejectsCancelForNonPendingRequest() throws Exception {
        User teacher = saveUser("visibility-cancel-decided@example.com", UserRole.TEACHER);
        String teacherToken = loginAndGetAccessToken(teacher.getEmail());
        long courseId = insertCourse(teacher, "APPROVED", true);
        long requestId = createRequest(teacherToken, courseId, "HIDE", "Retired course");
        jdbc.update("update course_visibility_requests set status='APPROVED' where id=?", requestId);

        mockMvc.perform(delete("/api/teacher/content/courses/{id}/visibility-requests/{requestId}",
                        courseId, requestId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken))
                .andExpect(status().isBadRequest());

        assertThat(jdbc.queryForObject(
                "select status from course_visibility_requests where id=?", String.class, requestId))
                .isEqualTo("APPROVED");
    }

    @Test
    void otherTeacherCannotCancelOrCreateForOwnedCourse() throws Exception {
        User owner = saveUser("visibility-owner@example.com", UserRole.TEACHER);
        User other = saveUser("visibility-other@example.com", UserRole.TEACHER);
        String ownerToken = loginAndGetAccessToken(owner.getEmail());
        String otherToken = loginAndGetAccessToken(other.getEmail());
        long courseId = insertCourse(owner, "APPROVED", true);
        long requestId = createRequest(ownerToken, courseId, "HIDE", "Retired course");

        mockMvc.perform(post("/api/teacher/content/courses/{id}/visibility-requests", courseId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"HIDE","reason":"Not mine"}
                                """))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/teacher/content/courses/{id}/visibility-requests/{requestId}",
                        courseId, requestId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken))
                .andExpect(status().isNotFound());

        assertThat(jdbc.queryForObject(
                "select status from course_visibility_requests where id=?", String.class, requestId))
                .isEqualTo("PENDING");
    }

    @Test
    void courseListAndDetailReturnLatestVisibilityRequest() throws Exception {
        User teacher = saveUser("visibility-list@example.com", UserRole.TEACHER);
        String teacherToken = loginAndGetAccessToken(teacher.getEmail());
        long courseId = insertCourse(teacher, "APPROVED", true);
        long hideRequestId = createRequest(teacherToken, courseId, "HIDE", "Retired course");

        mockMvc.perform(get("/api/teacher/content/courses")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(courseId))
                .andExpect(jsonPath("$.content[0].latestVisibilityRequest.id").value(hideRequestId))
                .andExpect(jsonPath("$.content[0].latestVisibilityRequest.status").value("PENDING"))
                .andExpect(jsonPath("$.content[0].latestVisibilityRequest.type").value("HIDE"))
                .andExpect(jsonPath("$.content[0].latestVisibilityRequest.reason").value("Retired course"));

        mockMvc.perform(get("/api/teacher/content/courses/{id}", courseId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.latestVisibilityRequest.id").value(hideRequestId))
                .andExpect(jsonPath("$.latestVisibilityRequest.status").value("PENDING"));

        mockMvc.perform(delete("/api/teacher/content/courses/{id}/visibility-requests/{requestId}",
                        courseId, hideRequestId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken))
                .andExpect(status().isOk());

        jdbc.update("update courses set status='HIDDEN', hidden_at=current_timestamp where id=?", courseId);
        long showRequestId = createRequest(teacherToken, courseId, "SHOW", "Offering it again");

        mockMvc.perform(get("/api/teacher/content/courses/{id}", courseId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.latestVisibilityRequest.id").value(showRequestId))
                .andExpect(jsonPath("$.latestVisibilityRequest.type").value("SHOW"))
                .andExpect(jsonPath("$.hiddenAt").exists());
    }

    private long createRequest(String token, long courseId, String type, String reason) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/teacher/content/courses/{id}/visibility-requests", courseId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"%s","reason":"%s"}
                                """.formatted(type, reason)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return body.get("id").asLong();
    }

    private long insertCourse(User teacher, String status, boolean published) {
        jdbc.update("""
                insert into courses(teacher_id,name,type,level,status,published_at)
                values (?, 'Visibility Course', 'GRAMMAR', 'A2', ?, ?)
                """, teacher.getId(), status, published ? Timestamp.from(Instant.now()) : null);
        return jdbc.queryForObject("select id from courses where teacher_id=?", Long.class, teacher.getId());
    }

    private User saveUser(String email, UserRole role) {
        User user = new User();
        user.setEmail(email);
        user.setFullName(role.name() + " User");
        user.setRole(role);
        user.setPasswordHash(passwordEncoder.encode("Password123"));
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
}
