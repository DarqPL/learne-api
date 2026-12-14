package com.learne.backend.admin.content;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.learne.backend.domain.auth.User;
import com.learne.backend.domain.auth.UserRepository;
import com.learne.backend.domain.auth.UserRole;
import com.learne.backend.testsupport.SubmissionHttpPostgresSupport;
import com.learne.backend.testsupport.TestDatabaseCleaner;
import java.sql.Timestamp;
import java.time.Instant;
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
@SpringBootTest(properties = "app.cache.invalidation-outbox.fixed-delay=3600000")
class AdminCourseVisibilityRequestApiTests extends SubmissionHttpPostgresSupport {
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
    void pendingCountsIncludesPendingVisibilityRequest() throws Exception {
        User admin = saveUser("counts-admin@example.com", UserRole.ADMIN);
        User teacher = saveUser("counts-teacher@example.com", UserRole.TEACHER);
        String adminToken = loginAndGetAccessToken(admin.getEmail());
        long courseId = insertCourse(teacher, "Counts Course", "APPROVED", Instant.now());
        insertRequest(courseId, teacher.getId(), "HIDE", "PENDING", "Retire", Instant.now());

        mockMvc.perform(get("/api/admin/content/pending-counts")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.courses").value(0))
                .andExpect(jsonPath("$.covers").value(0))
                .andExpect(jsonPath("$.visibilityRequests").value(1));
    }

    @Test
    void listsOnlyPendingRequests() throws Exception {
        User teacher = saveUser("admin-visibility-list@example.com", UserRole.TEACHER);
        User admin = saveUser("admin-visibility-list-admin@example.com", UserRole.ADMIN);
        String adminToken = loginAndGetAccessToken(admin.getEmail());
        long pendingCourseId = insertCourse(teacher, "Pending Course", "APPROVED", Instant.now());
        long decidedCourseId = insertCourse(teacher, "Decided Course", "APPROVED", Instant.now());
        long pendingRequestId = insertRequest(pendingCourseId, teacher.getId(), "HIDE", "PENDING",
                "Retired course", Instant.now().minusSeconds(60));
        insertRequest(decidedCourseId, teacher.getId(), "HIDE", "APPROVED",
                "Old request", Instant.now().minusSeconds(120));

        mockMvc.perform(get("/api/admin/content/course-visibility-requests/pending")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(pendingRequestId))
                .andExpect(jsonPath("$[0].courseId").value(pendingCourseId))
                .andExpect(jsonPath("$[0].courseName").value("Pending Course"))
                .andExpect(jsonPath("$[0].courseDescription").value("Visibility test course"))
                .andExpect(jsonPath("$[0].courseLevel").value("A2"))
                .andExpect(jsonPath("$[0].courseType").value("GRAMMAR"))
                .andExpect(jsonPath("$[0].pricingType").value("FREE"))
                .andExpect(jsonPath("$[0].courseStatus").value("APPROVED"))
                .andExpect(jsonPath("$[0].publishedAt").exists())
                .andExpect(jsonPath("$[0].teacherId").value(teacher.getId()))
                .andExpect(jsonPath("$[0].teacherName").value("TEACHER User"))
                .andExpect(jsonPath("$[0].teacherEmail").value("admin-visibility-list@example.com"))
                .andExpect(jsonPath("$[0].type").value("HIDE"))
                .andExpect(jsonPath("$[0].status").value("PENDING"))
                .andExpect(jsonPath("$[0].reason").value("Retired course"))
                .andExpect(jsonPath("$[0].requestedAt").exists())
                .andExpect(jsonPath("$[0].decidedAt").doesNotExist())
                .andExpect(jsonPath("$[0].decidedByName").doesNotExist());
    }

    @Test
    void approvesHideAndHidesCourse() throws Exception {
        User teacher = saveUser("admin-visibility-hide@example.com", UserRole.TEACHER);
        User admin = saveUser("admin-visibility-hide-admin@example.com", UserRole.ADMIN);
        String adminToken = loginAndGetAccessToken(admin.getEmail());
        long courseId = insertCourse(teacher, "Hide Course", "APPROVED", Instant.now());
        long requestId = insertRequest(courseId, teacher.getId(), "HIDE", "PENDING",
                "Retired course", Instant.now().minusSeconds(60));

        mockMvc.perform(post("/api/admin/content/course-visibility-requests/{id}/approve", requestId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(requestId))
                .andExpect(jsonPath("$.type").value("HIDE"))
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.courseStatus").value("HIDDEN"))
                .andExpect(jsonPath("$.decidedAt").exists())
                .andExpect(jsonPath("$.decidedByName").value("ADMIN User"))
                .andExpect(jsonPath("$.decisionReason").doesNotExist());

        assertThat(jdbc.queryForMap("select status,hidden_at,hidden_by from courses where id=?", courseId))
                .containsEntry("status", "HIDDEN")
                .containsEntry("hidden_by", admin.getId());
        assertThat(jdbc.queryForObject("select hidden_at from courses where id=?", Timestamp.class, courseId))
                .isNotNull();
        assertThat(jdbc.queryForMap(
                "select status,decided_by,decision_reason from course_visibility_requests where id=?", requestId))
                .containsEntry("status", "APPROVED")
                .containsEntry("decided_by", admin.getId())
                .containsEntry("decision_reason", null);
        assertThat(jdbc.queryForObject(
                "select decided_at from course_visibility_requests where id=?", Timestamp.class, requestId))
                .isNotNull();
    }

    @Test
    void approvesShowAndRestoresCourseWithoutChangingPublishedAt() throws Exception {
        User teacher = saveUser("admin-visibility-show@example.com", UserRole.TEACHER);
        User admin = saveUser("admin-visibility-show-admin@example.com", UserRole.ADMIN);
        String adminToken = loginAndGetAccessToken(admin.getEmail());
        Instant publishedAt = Instant.parse("2026-01-02T03:04:05Z");
        long courseId = insertCourse(teacher, "Show Course", "HIDDEN", publishedAt);
        jdbc.update("update courses set hidden_at=?, hidden_by=? where id=?",
                Timestamp.from(Instant.parse("2026-02-03T04:05:06Z")), teacher.getId(), courseId);
        long requestId = insertRequest(courseId, teacher.getId(), "SHOW", "PENDING",
                "Offering it again", Instant.now().minusSeconds(60));
        Timestamp publishedBefore = jdbc.queryForObject(
                "select published_at from courses where id=?", Timestamp.class, courseId);

        mockMvc.perform(post("/api/admin/content/course-visibility-requests/{id}/approve", requestId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("SHOW"))
                .andExpect(jsonPath("$.status").value("APPROVED"));

        Map<String, Object> course = jdbc.queryForMap(
                "select status,hidden_at,hidden_by,published_at from courses where id=?", courseId);
        assertThat(course)
                .containsEntry("status", "APPROVED")
                .containsEntry("hidden_at", null)
                .containsEntry("hidden_by", null);
        assertThat(course.get("published_at")).isEqualTo(publishedBefore);
    }

    @Test
    void rejectingRequiresReasonAndLeavesCourseUnchanged() throws Exception {
        User teacher = saveUser("admin-visibility-reject@example.com", UserRole.TEACHER);
        User admin = saveUser("admin-visibility-reject-admin@example.com", UserRole.ADMIN);
        String adminToken = loginAndGetAccessToken(admin.getEmail());
        long courseId = insertCourse(teacher, "Reject Course", "APPROVED", Instant.now());
        long requestId = insertRequest(courseId, teacher.getId(), "HIDE", "PENDING",
                "Retired course", Instant.now().minusSeconds(60));

        mockMvc.perform(post("/api/admin/content/course-visibility-requests/{id}/reject", requestId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason":"   "}
                                """))
                .andExpect(status().isBadRequest());

        assertThat(jdbc.queryForObject(
                "select status from course_visibility_requests where id=?", String.class, requestId))
                .isEqualTo("PENDING");
        assertThat(jdbc.queryForMap("select status,hidden_at,hidden_by from courses where id=?", courseId))
                .containsEntry("status", "APPROVED")
                .containsEntry("hidden_at", null)
                .containsEntry("hidden_by", null);

        mockMvc.perform(post("/api/admin/content/course-visibility-requests/{id}/reject", requestId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason":"  Course is outdated  "}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.decisionReason").value("Course is outdated"))
                .andExpect(jsonPath("$.decidedByName").value("ADMIN User"));

        assertThat(jdbc.queryForMap(
                "select status,decision_reason,decided_by from course_visibility_requests where id=?", requestId))
                .containsEntry("status", "REJECTED")
                .containsEntry("decision_reason", "Course is outdated")
                .containsEntry("decided_by", admin.getId());
        assertThat(jdbc.queryForMap("select status,hidden_at,hidden_by from courses where id=?", courseId))
                .containsEntry("status", "APPROVED")
                .containsEntry("hidden_at", null)
                .containsEntry("hidden_by", null);
    }

    @Test
    void approvingAnAlreadyDecidedRequestReturnsConflict() throws Exception {
        User teacher = saveUser("admin-visibility-conflict@example.com", UserRole.TEACHER);
        User admin = saveUser("admin-visibility-conflict-admin@example.com", UserRole.ADMIN);
        String adminToken = loginAndGetAccessToken(admin.getEmail());
        long courseId = insertCourse(teacher, "Conflict Course", "APPROVED", Instant.now());
        long requestId = insertRequest(courseId, teacher.getId(), "HIDE", "PENDING",
                "Retired course", Instant.now().minusSeconds(60));

        mockMvc.perform(post("/api/admin/content/course-visibility-requests/{id}/approve", requestId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/admin/content/course-visibility-requests/{id}/approve", requestId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isConflict());

        assertThat(jdbc.queryForObject(
                "select status from course_visibility_requests where id=?", String.class, requestId))
                .isEqualTo("APPROVED");
        assertThat(jdbc.queryForObject("select status from courses where id=?", String.class, courseId))
                .isEqualTo("HIDDEN");
        assertThat(jdbc.queryForObject(
                "select count(*) from user_notifications where user_id=?", Integer.class, teacher.getId()))
                .isOne();
    }

    @Test
    void decisionsCreateTeacherNotifications() throws Exception {
        User teacher = saveUser("admin-visibility-notify@example.com", UserRole.TEACHER);
        User admin = saveUser("admin-visibility-notify-admin@example.com", UserRole.ADMIN);
        String adminToken = loginAndGetAccessToken(admin.getEmail());
        long hideCourseId = insertCourse(teacher, "Notify Hide Course", "APPROVED", Instant.now());
        long rejectCourseId = insertCourse(teacher, "Notify Reject Course", "APPROVED", Instant.now());
        long approveRequestId = insertRequest(hideCourseId, teacher.getId(), "HIDE", "PENDING",
                "Retired course", Instant.now().minusSeconds(60));
        long rejectRequestId = insertRequest(rejectCourseId, teacher.getId(), "HIDE", "PENDING",
                "Retired course", Instant.now().minusSeconds(30));

        mockMvc.perform(post("/api/admin/content/course-visibility-requests/{id}/approve", approveRequestId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/admin/content/course-visibility-requests/{id}/reject", rejectRequestId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason":"Course is outdated"}
                                """))
                .andExpect(status().isOk());

        Map<String, Object> approved = jdbc.queryForMap("""
                select type,dedupe_key,message from user_notifications
                where user_id=? and type='COURSE_VISIBILITY_REQUEST_APPROVED'
                """, teacher.getId());
        assertThat(approved.get("dedupe_key"))
                .isEqualTo("course-visibility-request:" + approveRequestId + ":APPROVED");
        assertThat((String) approved.get("message"))
                .contains("Notify Hide Course", "hide", "approved");

        Map<String, Object> rejected = jdbc.queryForMap("""
                select type,dedupe_key,message from user_notifications
                where user_id=? and type='COURSE_VISIBILITY_REQUEST_REJECTED'
                """, teacher.getId());
        assertThat(rejected.get("dedupe_key"))
                .isEqualTo("course-visibility-request:" + rejectRequestId + ":REJECTED");
        assertThat((String) rejected.get("message"))
                .contains("Notify Reject Course", "hide", "rejected", "Course is outdated");
        assertThat(jdbc.queryForObject(
                "select count(*) from user_notifications where user_id=?", Integer.class, teacher.getId()))
                .isEqualTo(2);
    }

    private long insertCourse(User teacher, String name, String status, Instant publishedAt) {
        jdbc.update("""
                insert into courses(teacher_id,name,description,type,level,status,published_at)
                values (?, ?, 'Visibility test course', 'GRAMMAR', 'A2', ?, ?)
                """, teacher.getId(), name, status,
                publishedAt == null ? null : Timestamp.from(publishedAt));
        return jdbc.queryForObject("select id from courses where name=?", Long.class, name);
    }

    private long insertRequest(long courseId, long teacherId, String type, String status,
                               String reason, Instant requestedAt) {
        jdbc.update("""
                insert into course_visibility_requests(
                    course_id,teacher_id,request_type,status,reason,requested_at)
                values (?,?,?,?,?,?)
                """, courseId, teacherId, type, status, reason, Timestamp.from(requestedAt));
        return jdbc.queryForObject("""
                select id from course_visibility_requests where course_id=? order by id desc limit 1
                """, Long.class, courseId);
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
