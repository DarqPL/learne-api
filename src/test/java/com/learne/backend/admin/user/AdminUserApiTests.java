package com.learne.backend.admin.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learne.backend.cache.CacheKeySupport;
import com.learne.backend.cache.CacheNames;
import com.learne.backend.admin.user.service.TeacherInvitationMailService;
import com.learne.backend.admin.user.service.TemporaryPasswordGenerator;
import com.learne.backend.domain.auth.AccountOrigin;
import com.learne.backend.domain.auth.LockSource;
import com.learne.backend.domain.auth.RefreshTokenRepository;
import com.learne.backend.domain.auth.User;
import com.learne.backend.domain.auth.UserRepository;
import com.learne.backend.domain.auth.UserRole;
import com.learne.backend.monetization.entity.Subscription;
import com.learne.backend.monetization.enums.PlanCode;
import com.learne.backend.monetization.enums.SubscriptionSource;
import com.learne.backend.monetization.enums.SubscriptionStatus;
import com.learne.backend.monetization.repository.SubscriptionRepository;
import com.learne.backend.testsupport.TestDatabaseCleaner;
import com.learne.backend.student.learning.entity.UserStats;
import com.learne.backend.student.learning.repository.CourseEnrollmentRepository;
import com.learne.backend.student.learning.repository.LearningActivityRepository;
import com.learne.backend.student.learning.repository.LearningPathItemRepository;
import com.learne.backend.student.learning.repository.LearningPathRepository;
import com.learne.backend.student.learning.repository.LessonProgressRepository;
import com.learne.backend.student.learning.repository.QuestionAnswerRepository;
import com.learne.backend.student.learning.repository.QuizAttemptRepository;
import com.learne.backend.student.learning.repository.UserStatsRepository;
import com.learne.backend.teacher.content.repository.CourseRepository;
import com.learne.backend.teacher.content.repository.LessonRepository;
import com.learne.backend.teacher.content.repository.QuestionOptionRepository;
import com.learne.backend.teacher.content.repository.QuestionRepository;
import com.learne.backend.teacher.content.repository.TopicRepository;
import com.learne.backend.teacher.profile.entity.TeacherProfile;
import com.learne.backend.teacher.profile.repository.TeacherProfileRepository;
import com.learne.backend.teacher.student.service.StudentInvitationCancellationService;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@ActiveProfiles("test")
@AutoConfigureMockMvc
@SpringBootTest
class AdminUserApiTests {
    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.learne.backend.admin.user.service.TeacherInvitationService invitations;

    @MockitoSpyBean
    private StudentInvitationCancellationService invitationCancellations;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private CapturingTeacherInvitationMailService teacherInvitationMailService;

    @Autowired
    private TeacherProfileRepository teacherProfileRepository;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private TopicRepository topicRepository;

    @Autowired
    private LessonRepository lessonRepository;

    @Autowired
    private QuestionRepository questionRepository;

    @Autowired
    private QuestionOptionRepository questionOptionRepository;

    @Autowired
    private QuestionAnswerRepository questionAnswerRepository;

    @Autowired
    private QuizAttemptRepository quizAttemptRepository;

    @Autowired
    private LearningActivityRepository learningActivityRepository;

    @Autowired
    private UserStatsRepository userStatsRepository;

    @Autowired
    private LessonProgressRepository lessonProgressRepository;

    @Autowired
    private CourseEnrollmentRepository courseEnrollmentRepository;

    @Autowired
    private LearningPathItemRepository learningPathItemRepository;

    @Autowired
    private LearningPathRepository learningPathRepository;

    @Autowired
    private SubscriptionRepository subscriptionRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private CacheManager cacheManager;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        TestDatabaseCleaner.clean(jdbcTemplate, cacheManager);
        teacherInvitationMailService.clear();
    }

    @Test
    void lockUserRequiresAdminRole() throws Exception {
        User student = saveUser("student@example.com", "Password123", UserRole.STUDENT);

        mockMvc.perform(post("/api/admin/users/%d/lock".formatted(student.getId())))
                .andExpect(status().isUnauthorized());

        String studentToken = loginAndGetAccessToken("student@example.com", "Password123");

        mockMvc.perform(post("/api/admin/users/%d/lock".formatted(student.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanLockUserAndRevokeAllRefreshTokens() throws Exception {
        User admin = saveUser("admin@example.com", "Password123", UserRole.ADMIN);
        User student = saveUser("student@example.com", "Password123", UserRole.STUDENT);
        Cookie studentRefreshCookie = loginAndGetRefreshCookie("student@example.com", "Password123");
        loginAndGetRefreshCookie("student@example.com", "Password123");
        String adminToken = loginAndGetAccessToken("admin@example.com", "Password123");

        assertThat(refreshTokenRepository.findAllByUserAndRevokedFalse(student)).hasSize(2);

        mockMvc.perform(post("/api/admin/users/%d/lock".formatted(student.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("User locked successfully."));

        User lockedStudent = userRepository.findById(student.getId()).orElseThrow();
        assertThat(lockedStudent.isLocked()).isTrue();
        assertThat(lockedStudent.getLockedAt()).isNotNull();
        assertThat(lockedStudent.getLockSource()).isEqualTo(LockSource.ADMIN);
        assertThat(refreshTokenRepository.findAllByUserAndRevokedFalse(lockedStudent)).isEmpty();

        mockMvc.perform(post("/api/auth/refresh").cookie(studentRefreshCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Refresh token is invalid."));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "student@example.com",
                                  "password": "Password123"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Account is not allowed to sign in."));
    }

    @Test
    void adminLockStudentCancelsPendingInvitation() throws Exception {
        saveUser("admin@example.com", "Password123", UserRole.ADMIN);
        User student = saveUser("student@example.com", "Password123", UserRole.STUDENT);
        UUID generation = UUID.randomUUID();
        student.setInvitationGeneration(generation);
        userRepository.save(student);
        String adminToken = loginAndGetAccessToken("admin@example.com", "Password123");

        mockMvc.perform(post("/api/admin/users/%d/lock".formatted(student.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("User locked successfully."));

        ArgumentCaptor<User> cancelled = ArgumentCaptor.forClass(User.class);
        verify(invitationCancellations).cancelPending(cancelled.capture());
        assertThat(cancelled.getValue().getId()).isEqualTo(student.getId());
        assertThat(cancelled.getValue().getInvitationGeneration()).isEqualTo(generation);

        User locked = userRepository.findById(student.getId()).orElseThrow();
        assertThat(locked.getLockSource()).isEqualTo(LockSource.ADMIN);
        assertThat(locked.isLocked()).isTrue();
    }

    @Test
    void adminLockTeacherDoesNotCancelStudentInvitation() throws Exception {
        saveUser("admin@example.com", "Password123", UserRole.ADMIN);
        User teacher = saveUser("teacher@example.com", "Password123", UserRole.TEACHER);
        teacher.setInvitationGeneration(UUID.randomUUID());
        userRepository.save(teacher);
        String adminToken = loginAndGetAccessToken("admin@example.com", "Password123");

        mockMvc.perform(post("/api/admin/users/%d/lock".formatted(teacher.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());

        verifyNoInteractions(invitationCancellations);
        assertThat(userRepository.findById(teacher.getId()).orElseThrow().getLockSource())
                .isEqualTo(LockSource.ADMIN);
    }

    @Test
    void adminCannotLockSelfAndMissingUserReturnsNotFound() throws Exception {
        User admin = saveUser("admin@example.com", "Password123", UserRole.ADMIN);
        String adminToken = loginAndGetAccessToken("admin@example.com", "Password123");

        mockMvc.perform(post("/api/admin/users/%d/lock".formatted(admin.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Admin cannot lock their own account."));

        mockMvc.perform(post("/api/admin/users/999999/lock")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("User not found."));
    }

    @Test
    void unlockUserRequiresAdminRole() throws Exception {
        User student = saveLockedUser("student@example.com", "Password123", UserRole.STUDENT);

        mockMvc.perform(post("/api/admin/users/%d/unlock".formatted(student.getId())))
                .andExpect(status().isUnauthorized());

        saveUser("another-student@example.com", "Password123", UserRole.STUDENT);
        String studentToken = loginAndGetAccessToken("another-student@example.com", "Password123");

        mockMvc.perform(post("/api/admin/users/%d/unlock".formatted(student.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanUnlockUserAndUserCanLoginAgain() throws Exception {
        saveUser("admin@example.com", "Password123", UserRole.ADMIN);
        User student = saveLockedUser("student@example.com", "Password123", UserRole.STUDENT);
        String adminToken = loginAndGetAccessToken("admin@example.com", "Password123");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "student@example.com",
                                  "password": "Password123"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Account is not allowed to sign in."));

        mockMvc.perform(post("/api/admin/users/%d/unlock".formatted(student.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("User unlocked successfully."));

        User unlockedStudent = userRepository.findById(student.getId()).orElseThrow();
        assertThat(unlockedStudent.isLocked()).isFalse();
        assertThat(unlockedStudent.getLockedAt()).isNull();
        assertThat(unlockedStudent.getLockSource()).isNull();

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "student@example.com",
                                  "password": "Password123"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.id").value(student.getId()));
    }

    @Test
    void legacyLockedUserWithoutLockSourceIsStillLocked() throws Exception {
        User admin = saveUser("admin@example.com", "Password123", UserRole.ADMIN);
        User student = saveUser("student@example.com", "Password123", UserRole.STUDENT);
        jdbcTemplate.update("""
                update users set is_locked = true, locked_at = ?, lock_source = null where id = ?
                """, OffsetDateTime.now(), student.getId());

        User legacyStudent = userRepository.findById(student.getId()).orElseThrow();
        assertThat(legacyStudent.isLocked()).isTrue();
        assertThat(legacyStudent.getLockSource()).isNull();

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "student@example.com",
                                  "password": "Password123"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Account is not allowed to sign in."));

        mockMvc.perform(get("/api/admin/students/%d".formatted(student.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + loginAndGetAccessToken("admin@example.com", "Password123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.locked").value(true));
    }

    @Test
    void unlockMissingUserReturnsNotFound() throws Exception {
        saveUser("admin@example.com", "Password123", UserRole.ADMIN);
        String adminToken = loginAndGetAccessToken("admin@example.com", "Password123");

        mockMvc.perform(post("/api/admin/users/999999/unlock")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("User not found."));
    }

    @Test
    void createTeacherRequiresAdminRole() throws Exception {
        saveUser("student@example.com", "Password123", UserRole.STUDENT);

        mockMvc.perform(post("/api/admin/teachers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "teacher@example.com",
                                  "fullName": "Teacher User"
                                }
                                """))
                .andExpect(status().isUnauthorized());

        String studentToken = loginAndGetAccessToken("student@example.com", "Password123");

        mockMvc.perform(post("/api/admin/teachers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "teacher@example.com",
                                  "fullName": "Teacher User"
                                }
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void resendRequiresAdminAndReturnsOnlySafeDeliveryFields() throws Exception {
        saveUser("admin@example.com", "Password123", UserRole.ADMIN);
        saveUser("student@example.com", "Password123", UserRole.STUDENT);
        String path = "/api/admin/teachers/42/invitation/resend";
        mockMvc.perform(post(path)).andExpect(status().isUnauthorized());
        mockMvc.perform(post(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + loginAndGetAccessToken("student@example.com", "Password123")))
                .andExpect(status().isForbidden());
        org.mockito.Mockito.when(invitations.resend(42L)).thenReturn(new com.learne.backend.admin.user.dto.InvitationDeliveryResponse(
                "QUEUED", java.time.Instant.parse("2026-10-19T00:00:00Z"), null, null, false));
        var result = mockMvc.perform(post(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + loginAndGetAccessToken("admin@example.com", "Password123")))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("QUEUED"))
                .andExpect(jsonPath("$.canResend").value(false))
                .andExpect(jsonPath("$.generation").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.temporaryPassword").doesNotExist()).andReturn();
        assertThat(objectMapper.readTree(result.getResponse().getContentAsString()).size()).isEqualTo(5);
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({
            "404,Teacher not found.",
            "409,Teacher invitation is not eligible for resend.",
            "409,Teacher invitation is already pending."})
    void resendReturnsSafeErrorEnvelope(int statusCode, String message) throws Exception {
        saveUser("admin@example.com", "Password123", UserRole.ADMIN);
        org.mockito.Mockito.when(invitations.resend(42L)).thenThrow(new com.learne.backend.shared.api.ApiException(
                org.springframework.http.HttpStatus.valueOf(statusCode), message));
        var result = mockMvc.perform(post("/api/admin/teachers/42/invitation/resend")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + loginAndGetAccessToken("admin@example.com", "Password123")))
                .andExpect(status().is(statusCode))
                .andExpect(jsonPath("$.message").value(message))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.generation").doesNotExist())
                .andExpect(jsonPath("$.payload").doesNotExist()).andReturn();
        var body = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(body.has("stackTrace")).isFalse();
        assertThat(body.has("exception")).isFalse();
    }

    @Test
    void adminCanCreateTeacherWithTemporaryPasswordAndMustChangePassword() throws Exception {
        saveUser("admin@example.com", "Password123", UserRole.ADMIN);
        String adminToken = loginAndGetAccessToken("admin@example.com", "Password123");
        cacheManager.getCache(CacheNames.ADMIN_DASHBOARD).put(CacheKeySupport.adminDashboard(), "stale-admin-dashboard");

        mockMvc.perform(post("/api/admin/teachers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": " Teacher@Example.com ",
                                  "fullName": "Teacher User"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.email").value("teacher@example.com"))
                .andExpect(jsonPath("$.fullName").value("Teacher User"))
                .andExpect(jsonPath("$.role").value("TEACHER"))
                .andExpect(jsonPath("$.mustChangePassword").value(true))
                .andExpect(jsonPath("$.temporaryPassword").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        User teacher = userRepository.findByEmail("teacher@example.com").orElseThrow();
        assertThat(teacher.getRole()).isEqualTo(UserRole.TEACHER);
        assertThat(teacher.isActive()).isTrue();
        assertThat(teacher.isLocked()).isFalse();
        assertThat(teacher.isMustChangePassword()).isTrue();
        assertThat(teacher.getInvitationGeneration()).isNotNull();
        assertThat(teacher.getAccountOrigin()).isEqualTo(com.learne.backend.domain.auth.AccountOrigin.ADMIN_CREATED);
        assertThat(passwordEncoder.matches("TempPassword123", teacher.getPasswordHash())).isTrue();
        assertThat(teacherInvitationMailService.sentMessages())
                .containsExactly(new SentTeacherInvitation("teacher@example.com", "Teacher User", "TempPassword123"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "teacher@example.com",
                                  "password": "TempPassword123"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("TEACHER"))
                .andExpect(jsonPath("$.user.mustChangePassword").value(true));
        assertThat(cacheManager.getCache(CacheNames.ADMIN_DASHBOARD).get(CacheKeySupport.adminDashboard())).isNull();
    }

    @Test
    void createTeacherRejectsDuplicateEmail() throws Exception {
        saveUser("admin@example.com", "Password123", UserRole.ADMIN);
        saveUser("teacher@example.com", "Password123", UserRole.TEACHER);
        String adminToken = loginAndGetAccessToken("admin@example.com", "Password123");

        mockMvc.perform(post("/api/admin/teachers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "Teacher@Example.com",
                                  "fullName": "Teacher User"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Email is already registered."));

        assertThat(teacherInvitationMailService.sentMessages()).isEmpty();
    }

    @Test
    void listTeachersRequiresAdminRole() throws Exception {
        User student = saveUser("student@example.com", "Password123", UserRole.STUDENT);

        mockMvc.perform(get("/api/admin/teachers"))
                .andExpect(status().isUnauthorized());

        String studentToken = loginAndGetAccessToken("student@example.com", "Password123");

        mockMvc.perform(get("/api/admin/teachers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanListTeachersWithProfileStatus() throws Exception {
        saveUser("admin@example.com", "Password123", UserRole.ADMIN);
        User teacherWithProfile = saveUser("teacher-a@example.com", "Password123", UserRole.TEACHER);
        User teacherWithoutProfile = saveUser("teacher-b@example.com", "Password123", UserRole.TEACHER);
        User lockedTeacher = saveLockedUser("teacher-c@example.com", "Password123", UserRole.TEACHER);
        saveUser("student@example.com", "Password123", UserRole.STUDENT);

        TeacherProfile profile = new TeacherProfile();
        profile.setUser(teacherWithProfile);
        profile.setBio("Giang vien tieng Anh giao tiep");
        profile.setExpertise("Communication, Grammar");
        profile.setYearsOfExperience(3);
        teacherProfileRepository.save(profile);

        String adminToken = loginAndGetAccessToken("admin@example.com", "Password123");

        var delivery = new com.learne.backend.admin.user.dto.InvitationDeliveryResponse(
                "SENT", java.time.Instant.parse("2026-10-19T00:00:00Z"), java.time.Instant.parse("2026-10-19T00:01:00Z"), null, false);
        org.mockito.Mockito.when(invitations.deliveryByTeacherIds(org.mockito.ArgumentMatchers.anyList()))
                .thenReturn(java.util.Map.of(teacherWithProfile.getId(), delivery));
        var before = userRepository.findById(teacherWithProfile.getId()).orElseThrow();
        var response = mockMvc.perform(get("/api/admin/teachers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(3))
                .andExpect(jsonPath("$.content[?(@.userId == %d)].fullName".formatted(teacherWithProfile.getId())).value("TEACHER User"))
                .andExpect(jsonPath("$.content[?(@.userId == %d)].locked".formatted(teacherWithProfile.getId())).value(false))
                .andExpect(jsonPath("$.content[?(@.userId == %d)].mustChangePassword".formatted(teacherWithProfile.getId())).value(false))
                .andExpect(jsonPath("$.content[?(@.userId == %d)].profileStatus".formatted(teacherWithProfile.getId())).value("ACTIVE"))
                .andExpect(jsonPath("$.content[?(@.userId == %d)].completed".formatted(teacherWithProfile.getId())).value(true))
                .andExpect(jsonPath("$.content[?(@.userId == %d)].profileStatus".formatted(teacherWithoutProfile.getId())).value((Object) null))
                .andExpect(jsonPath("$.content[?(@.userId == %d)].completed".formatted(teacherWithoutProfile.getId())).value(false))
                .andExpect(jsonPath("$.content[?(@.userId == %d)].locked".formatted(lockedTeacher.getId())).value(true))
                .andReturn();
        var content = objectMapper.readTree(response.getResponse().getContentAsString()).get("content");
        JsonNode teacherDto = null;
        for (JsonNode item : content) if (item.get("userId").asLong() == teacherWithProfile.getId()) teacherDto = item;
        assertThat(teacherDto).isNotNull();
        var invitation = teacherDto.get("invitationDelivery");
        assertThat(invitation.get("status").asText()).isEqualTo("SENT");
        assertThat(invitation.get("requestedAt").asText()).isEqualTo("2026-10-19T00:00:00Z");
        assertThat(invitation.get("completedAt").asText()).isEqualTo("2026-10-19T00:01:00Z");
        assertThat(invitation.get("failureCode").isNull()).isTrue();
        assertThat(invitation.get("canResend").asBoolean()).isFalse();
        assertThat(invitation.size()).isEqualTo(5);
        assertThat(teacherDto.has("invitationGeneration")).isFalse();
        assertThat(teacherDto.has("passwordHash")).isFalse();
        org.mockito.Mockito.verify(invitations).deliveryByTeacherIds(List.of(teacherWithProfile.getId(), teacherWithoutProfile.getId(), lockedTeacher.getId()));
        var after = userRepository.findById(teacherWithProfile.getId()).orElseThrow();
        assertThat(after.getPasswordHash()).isEqualTo(before.getPasswordHash());
        assertThat(after.getInvitationGeneration()).isEqualTo(before.getInvitationGeneration());
    }

    @Test
    void listStudentsRequiresAdminAndReturnsLearningStats() throws Exception {
        saveUser("admin@example.com", "Password123", UserRole.ADMIN);
        User student = saveUser("student@example.com", "Password123", UserRole.STUDENT);
        saveUserStats(student, 250, 4, 6);

        mockMvc.perform(get("/api/admin/students"))
                .andExpect(status().isUnauthorized());

        String adminToken = loginAndGetAccessToken("admin@example.com", "Password123");

        mockMvc.perform(get("/api/admin/students")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].userId").value(student.getId()))
                .andExpect(jsonPath("$.content[0].totalXp").value(250))
                .andExpect(jsonPath("$.content[0].currentStreakDays").value(4));
    }

    @Test
    void listStudentsDefaultsMissingStatsToZero() throws Exception {
        saveUser("admin@example.com", "Password123", UserRole.ADMIN);
        User student = saveUser("student@example.com", "Password123", UserRole.STUDENT);

        String adminToken = loginAndGetAccessToken("admin@example.com", "Password123");

        mockMvc.perform(get("/api/admin/students")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].userId").value(student.getId()))
                .andExpect(jsonPath("$.content[0].totalXp").value(0))
                .andExpect(jsonPath("$.content[0].currentStreakDays").value(0))
                .andExpect(jsonPath("$.content[0].longestStreakDays").value(0))
                .andExpect(jsonPath("$.content[0].lastActivityDate").doesNotExist())
                .andExpect(jsonPath("$.content[0].enrollmentCount").value(0))
                .andExpect(jsonPath("$.content[0].completedLessonCount").value(0));
    }

    @Test
    void getStudentDetailRequiresAdminAndRejectsNonStudentIds() throws Exception {
        saveUser("admin@example.com", "Password123", UserRole.ADMIN);
        User student = saveUser("student@example.com", "Password123", UserRole.STUDENT);
        User teacher = saveUser("teacher@example.com", "Password123", UserRole.TEACHER);
        saveUserStats(student, 250, 4, 6);

        mockMvc.perform(get("/api/admin/students/%d".formatted(student.getId())))
                .andExpect(status().isUnauthorized());

        String adminToken = loginAndGetAccessToken("admin@example.com", "Password123");

        mockMvc.perform(get("/api/admin/students/%d".formatted(student.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(student.getId()))
                .andExpect(jsonPath("$.stats.totalXp").value(250));

        mockMvc.perform(get("/api/admin/students/%d".formatted(teacher.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void studentListShowsCurrentAndUpcomingPlans() throws Exception {
        saveUser("admin@example.com", "Password123", UserRole.ADMIN);
        User student = saveUser("student@example.com", "Password123", UserRole.STUDENT);
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Subscription current = saveSubscription(student, PlanCode.PRO, SubscriptionStatus.ACTIVE,
                SubscriptionSource.ADMIN_GRANT, now.minus(1, ChronoUnit.DAYS), now.plus(10, ChronoUnit.DAYS));
        Subscription next = saveSubscription(student, PlanCode.VIP, SubscriptionStatus.ACTIVE,
                SubscriptionSource.ADMIN_GRANT, now.plus(10, ChronoUnit.DAYS), now.plus(20, ChronoUnit.DAYS));
        String adminToken = loginAndGetAccessToken("admin@example.com", "Password123");

        MvcResult result = mockMvc.perform(get("/api/admin/students")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].planCode").value("PRO"))
                .andExpect(jsonPath("$.content[0].nextPlanCode").value("VIP"))
                .andReturn();

        JsonNode studentRow = objectMapper.readTree(result.getResponse().getContentAsString()).get("content").get(0);
        assertThat(Instant.parse(studentRow.get("planEndsAt").asText())).isEqualTo(current.getEndsAt());
        assertThat(Instant.parse(studentRow.get("nextPlanStartsAt").asText())).isEqualTo(next.getStartsAt());
    }

    @Test
    void studentListShowsFreeWhenNoActivePlan() throws Exception {
        saveUser("admin@example.com", "Password123", UserRole.ADMIN);
        User student = saveUser("student@example.com", "Password123", UserRole.STUDENT);
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        saveSubscription(student, PlanCode.VIP, SubscriptionStatus.CANCELLED,
                SubscriptionSource.ADMIN_GRANT, now.minus(10, ChronoUnit.DAYS), now.plus(10, ChronoUnit.DAYS));
        String adminToken = loginAndGetAccessToken("admin@example.com", "Password123");

        mockMvc.perform(get("/api/admin/students")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].planCode").value((Object) null))
                .andExpect(jsonPath("$.content[0].planEndsAt").value((Object) null))
                .andExpect(jsonPath("$.content[0].nextPlanCode").value((Object) null))
                .andExpect(jsonPath("$.content[0].nextPlanStartsAt").value((Object) null));
    }

    @Test
    void studentDetailShowsPlanHistory() throws Exception {
        User admin = saveUser("admin@example.com", "Password123", UserRole.ADMIN);
        User student = saveUser("student@example.com", "Password123", UserRole.STUDENT);
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);

        Subscription active = saveSubscription(student, PlanCode.PRO, SubscriptionStatus.ACTIVE,
                SubscriptionSource.ADMIN_GRANT, now.minus(1, ChronoUnit.DAYS), now.plus(10, ChronoUnit.DAYS));
        active.setGrantedBy(admin);
        active.setGrantReason("Active grant");
        active.setOriginalStartsAt(now.minus(5, ChronoUnit.DAYS));
        active.setOriginalEndsAt(now.plus(5, ChronoUnit.DAYS));
        active.setActivatedEarlyAt(now.minus(1, ChronoUnit.DAYS));
        active.setActivatedEarlyBy(admin);
        subscriptionRepository.save(active);

        Subscription cancelled = saveSubscription(student, PlanCode.VIP, SubscriptionStatus.CANCELLED,
                SubscriptionSource.ADMIN_GRANT, now.minus(20, ChronoUnit.DAYS), now.minus(10, ChronoUnit.DAYS));
        cancelled.setGrantedBy(admin);
        cancelled.setCancelledBy(admin);
        cancelled.setCancelledAt(now.minus(15, ChronoUnit.DAYS));
        cancelled.setCancelReason("Duplicate grant");
        subscriptionRepository.save(cancelled);

        Subscription future = saveSubscription(student, PlanCode.VIP, SubscriptionStatus.ACTIVE,
                SubscriptionSource.ADMIN_GRANT, now.plus(10, ChronoUnit.DAYS), now.plus(20, ChronoUnit.DAYS));
        future.setGrantedBy(admin);
        future.setGrantReason("Future grant");
        subscriptionRepository.save(future);

        String adminToken = loginAndGetAccessToken("admin@example.com", "Password123");

        MvcResult result = mockMvc.perform(get("/api/admin/students/%d".formatted(student.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentPlan.planCode").value("PRO"))
                .andExpect(jsonPath("$.currentPlan.source").value("ADMIN_GRANT"))
                .andExpect(jsonPath("$.nextPlan.planCode").value("VIP"))
                .andExpect(jsonPath("$.subscriptions.length()").value(3))
                .andReturn();

        JsonNode detail = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(Instant.parse(detail.get("currentPlan").get("startsAt").asText()))
                .isEqualTo(active.getStartsAt());
        assertThat(Instant.parse(detail.get("currentPlan").get("endsAt").asText()))
                .isEqualTo(active.getEndsAt());
        assertThat(Instant.parse(detail.get("nextPlan").get("startsAt").asText()))
                .isEqualTo(future.getStartsAt());

        JsonNode activeRow = findSubscription(detail, active.getId());
        assertThat(activeRow.get("state").asText()).isEqualTo("ACTIVE");
        assertThat(activeRow.get("grantedByName").asText()).isEqualTo("ADMIN User");
        assertThat(activeRow.get("grantReason").asText()).isEqualTo("Active grant");
        assertThat(Instant.parse(activeRow.get("originalStartsAt").asText()))
                .isEqualTo(active.getOriginalStartsAt());
        assertThat(Instant.parse(activeRow.get("originalEndsAt").asText()))
                .isEqualTo(active.getOriginalEndsAt());
        assertThat(Instant.parse(activeRow.get("activatedEarlyAt").asText()))
                .isEqualTo(active.getActivatedEarlyAt());
        assertThat(activeRow.get("activatedEarlyByName").asText()).isEqualTo("ADMIN User");

        JsonNode cancelledRow = findSubscription(detail, cancelled.getId());
        assertThat(cancelledRow.get("state").asText()).isEqualTo("CANCELLED");
        assertThat(cancelledRow.get("cancelledByName").asText()).isEqualTo("ADMIN User");
        assertThat(cancelledRow.get("cancelReason").asText()).isEqualTo("Duplicate grant");

        JsonNode futureRow = findSubscription(detail, future.getId());
        assertThat(futureRow.get("state").asText()).isEqualTo("UPCOMING");
    }

    @Test
    void studentDetailReportsProPlusEligibility() throws Exception {
        saveUser("admin@example.com", "Password123", UserRole.ADMIN);
        User teacherCreated = saveUserWithOrigin("teacher-created@example.com", "Password123",
                UserRole.STUDENT, AccountOrigin.TEACHER_CREATED);
        User selfRegistered = saveUserWithOrigin("self-registered@example.com", "Password123",
                UserRole.STUDENT, AccountOrigin.SELF_REGISTERED);
        String adminToken = loginAndGetAccessToken("admin@example.com", "Password123");

        mockMvc.perform(get("/api/admin/students/%d".formatted(teacherCreated.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.proPlusEligible").value(true));

        mockMvc.perform(get("/api/admin/students/%d".formatted(selfRegistered.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.proPlusEligible").value(false));
    }

    private User saveUser(String email, String password, UserRole role) {
        return saveUserWithOrigin(email, password, role, AccountOrigin.SELF_REGISTERED);
    }

    private User saveUserWithOrigin(String email, String password, UserRole role, AccountOrigin origin) {
        User user = new User();
        user.setEmail(email);
        user.setFullName(role.name() + " User");
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setRole(role);
        user.setActive(true);
        user.setLocked(false);
        user.setMustChangePassword(false);
        user.setAccountOrigin(origin);
        return userRepository.save(user);
    }

    private Subscription saveSubscription(User user, PlanCode planCode, SubscriptionStatus status,
                                          SubscriptionSource source, Instant startsAt, Instant endsAt) {
        Subscription subscription = new Subscription();
        subscription.setUser(user);
        subscription.setPlanCode(planCode);
        subscription.setStatus(status);
        subscription.setSource(source);
        subscription.setStartsAt(startsAt);
        subscription.setEndsAt(endsAt);
        return subscriptionRepository.save(subscription);
    }

    private JsonNode findSubscription(JsonNode detail, Long subscriptionId) {
        for (JsonNode row : detail.get("subscriptions")) {
            if (row.get("id").asLong() == subscriptionId) {
                return row;
            }
        }
        throw new AssertionError("Subscription " + subscriptionId + " was not present in history.");
    }

    private User saveLockedUser(String email, String password, UserRole role) {
        User user = saveUser(email, password, role);
        user.setLocked(true);
        user.setLockedAt(OffsetDateTime.now());
        return userRepository.save(user);
    }

    private UserStats saveUserStats(User user, int totalXp, int currentStreakDays, int longestStreakDays) {
        UserStats stats = new UserStats();
        stats.setUser(user);
        stats.setTotalXp(totalXp);
        stats.setCurrentStreakDays(currentStreakDays);
        stats.setLongestStreakDays(longestStreakDays);
        return userStatsRepository.save(stats);
    }

    private String loginAndGetAccessToken(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "%s"
                                }
                                """.formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return body.get("accessToken").asText();
    }

    private Cookie loginAndGetRefreshCookie(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "%s"
                                }
                                """.formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn();
        return result.getResponse().getCookie("refresh_token");
    }

    @TestConfiguration
    static class TestConfig {
        @Bean
        @Primary
        TemporaryPasswordGenerator temporaryPasswordGenerator() {
            return () -> "TempPassword123";
        }

        @Bean
        @Primary
        CapturingTeacherInvitationMailService capturingTeacherInvitationMailService() {
            return new CapturingTeacherInvitationMailService();
        }
    }

    record SentTeacherInvitation(String email, String fullName, String temporaryPassword) {
    }

    static class CapturingTeacherInvitationMailService extends TeacherInvitationMailService {
        private final List<SentTeacherInvitation> sentMessages = new ArrayList<>();

        CapturingTeacherInvitationMailService() {
            super(null);
        }

        @Override
        public void sendTeacherInvitation(User user, String temporaryPassword, java.util.UUID generation, java.time.Instant deadline) {
            sentMessages.add(new SentTeacherInvitation(user.getEmail(), user.getFullName(), temporaryPassword));
        }

        List<SentTeacherInvitation> sentMessages() {
            return List.copyOf(sentMessages);
        }

        void clear() {
            sentMessages.clear();
        }
    }
}
