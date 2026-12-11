package com.learne.backend.teacher.student;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learne.backend.cache.CacheKeySupport;
import com.learne.backend.cache.CacheNames;
import com.learne.backend.domain.auth.AccountOrigin;
import com.learne.backend.domain.auth.LockSource;
import com.learne.backend.domain.auth.RefreshTokenRepository;
import com.learne.backend.domain.auth.User;
import com.learne.backend.domain.auth.UserRepository;
import com.learne.backend.domain.auth.UserRole;
import com.learne.backend.teacher.student.dto.TeacherStudentInvitationResponse;
import com.learne.backend.teacher.student.service.StudentInvitationCancellationService;
import com.learne.backend.teacher.student.service.StudentInvitationDeliveryService;
import com.learne.backend.teacher.student.service.StudentInvitationMailService;
import com.learne.backend.testsupport.TestDatabaseCleaner;
import jakarta.servlet.http.Cookie;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.cache.CacheManager;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@ActiveProfiles("test")
@AutoConfigureMockMvc
@SpringBootTest
class TeacherStudentApiTests {

    @MockitoBean
    private StudentInvitationMailService mailService;

    @MockitoBean
    private StudentInvitationDeliveryService deliveryService;

    @MockitoSpyBean
    private StudentInvitationCancellationService invitationCancellations;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private CacheManager cacheManager;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        TestDatabaseCleaner.clean(jdbcTemplate, cacheManager);
        when(deliveryService.deliveryByStudentIds(anyList())).thenReturn(Map.of());
    }

    @Test
    void createPersistsTeacherCreatedStudentAndRequestsInvitationMail() throws Exception {
        User teacher = saveUser("teacher@example.com", "Teacher User", UserRole.TEACHER);
        String token = loginAndGetAccessToken("teacher@example.com", "Password123");
        cacheManager.getCache(CacheNames.ADMIN_DASHBOARD).put(CacheKeySupport.adminDashboard(), "stale");

        mockMvc.perform(post("/api/teacher/students")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", " Learner ",
                                "email", " Student@Example.com "))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.fullName").value("Learner"))
                .andExpect(jsonPath("$.email").value("student@example.com"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.locked").value(false))
                .andExpect(jsonPath("$.lockSource").value((Object) null))
                .andExpect(jsonPath("$.mustChangePassword").value(true))
                .andExpect(jsonPath("$.invitationDelivery.status").value("QUEUED"))
                .andExpect(jsonPath("$.invitationDelivery.canResend").value(false))
                .andExpect(jsonPath("$.temporaryPassword").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.invitationGeneration").doesNotExist());

        User saved = userRepository.findByEmailIgnoreCase("student@example.com").orElseThrow();
        assertThat(saved.getRole()).isEqualTo(UserRole.STUDENT);
        assertThat(saved.getAccountOrigin()).isEqualTo(AccountOrigin.TEACHER_CREATED);
        assertThat(saved.getOwnerTeacher().getId()).isEqualTo(teacher.getId());
        assertThat(saved.isMustChangePassword()).isTrue();
        assertThat(saved.isActive()).isTrue();
        assertThat(saved.isLocked()).isFalse();
        assertThat(saved.getInvitationGeneration()).isNotNull();

        ArgumentCaptor<User> studentCaptor = ArgumentCaptor.forClass(User.class);
        ArgumentCaptor<String> passwordCaptor = ArgumentCaptor.forClass(String.class);
        verify(mailService).sendStudentInvitation(studentCaptor.capture(), passwordCaptor.capture(),
                eq(saved.getInvitationGeneration()), any(Instant.class));
        assertThat(studentCaptor.getValue().getId()).isEqualTo(saved.getId());
        assertThat(passwordCaptor.getValue()).isNotBlank();
        assertThat(passwordEncoder.matches(passwordCaptor.getValue(), saved.getPasswordHash())).isTrue();
        assertThat(cacheManager.getCache(CacheNames.ADMIN_DASHBOARD).get(CacheKeySupport.adminDashboard())).isNull();
    }

    @Test
    void duplicateEmailReturns409() throws Exception {
        User teacher = saveUser("teacher@example.com", "Teacher User", UserRole.TEACHER);
        saveStudent(teacher, "Existing Student", "student@example.com");
        String token = loginAndGetAccessToken("teacher@example.com", "Password123");

        mockMvc.perform(post("/api/teacher/students")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Another Student",
                                "email", " Student@Example.com "))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Email is already registered."));

        verify(mailService, never()).sendStudentInvitation(any(), any(), any(), any());
    }

    @Test
    void emailOfTwoHundredFiftyFiveCharactersIsAccepted() throws Exception {
        saveUser("teacher@example.com", "Teacher User", UserRole.TEACHER);
        String token = loginAndGetAccessToken("teacher@example.com", "Password123");
        String boundaryEmail = "a".repeat(64) + "@" + "b".repeat(63) + "." + "b".repeat(63) + "." + "b".repeat(62);
        assertThat(boundaryEmail).hasSize(255);

        mockMvc.perform(post("/api/teacher/students")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Boundary Student",
                                "email", boundaryEmail))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(boundaryEmail));
    }

    @ParameterizedTest
    @MethodSource("invalidIdentities")
    void emailBoundaryAndControlCharactersReturn400(String fullName, String email) throws Exception {
        saveUser("teacher@example.com", "Teacher User", UserRole.TEACHER);
        String token = loginAndGetAccessToken("teacher@example.com", "Password123");
        String body = objectMapper.writeValueAsString(Map.of("fullName", fullName, "email", email));

        mockMvc.perform(post("/api/teacher/students")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());

        verify(mailService, never()).sendStudentInvitation(any(), any(), any(), any());
    }

    static Stream<Arguments> invalidIdentities() {
        return Stream.of(
                Arguments.of("Valid Student", "a".repeat(244) + "@example.com"),
                Arguments.of("Valid Student", "\u0001student@example.com"),
                Arguments.of("Valid Student", "student\u007F@example.com"),
                Arguments.of("Valid Student", "student@localhost"),
                Arguments.of("Valid Student", "student@example"),
                Arguments.of(" Control\u0001Name ", "student@example.com"),
                Arguments.of(" ", "student@example.com"),
                Arguments.of("x".repeat(256), "student@example.com"));
    }

    @Test
    void listReturnsOnlyOwnedStudentsAndSearchesNameOrEmail() throws Exception {
        User teacher = saveUser("teacher@example.com", "Teacher User", UserRole.TEACHER);
        User otherTeacher = saveUser("other.teacher@example.com", "Other Teacher", UserRole.TEACHER);
        User alice = saveStudent(teacher, "Alice Nguyen", "alice@example.com");
        User bob = saveStudent(teacher, "Bob Percent", "bob!%literal@example.com");
        User otherAlice = saveStudent(otherTeacher, "Alice Other", "alice.other@example.com");
        String token = loginAndGetAccessToken("teacher@example.com", "Password123");
        when(deliveryService.deliveryByStudentIds(anyList())).thenReturn(Map.of(
                alice.getId(), new TeacherStudentInvitationResponse(
                        "SENT", Instant.parse("2026-12-11T10:00:00Z"), Instant.parse("2026-12-11T10:01:00Z"),
                        null, false)));

        mockMvc.perform(get("/api/teacher/students")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(bob.getId()))
                .andExpect(jsonPath("$.content[1].id").value(alice.getId()))
                .andExpect(jsonPath("$.content[?(@.id == %d)].email".formatted(alice.getId()))
                        .value("alice@example.com"))
                .andExpect(jsonPath("$.content[?(@.id == %d)].invitationDelivery.status".formatted(alice.getId()))
                        .value("SENT"))
                .andExpect(jsonPath("$.content[?(@.id == %d)].invitationDelivery.canResend".formatted(alice.getId()))
                        .value(false))
                .andExpect(jsonPath("$.content[?(@.id == %d)]".formatted(otherAlice.getId())).isEmpty());

        mockMvc.perform(get("/api/teacher/students").param("q", "ALICE")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(alice.getId()));

        mockMvc.perform(get("/api/teacher/students").param("q", "alice@other")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));

        mockMvc.perform(get("/api/teacher/students").param("q", "%")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(bob.getId()));

        mockMvc.perform(get("/api/teacher/students").param("q", "!")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(bob.getId()));

        mockMvc.perform(get("/api/teacher/students").param("q", "_")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    @Test
    void teacherLockSetsTeacherSourceAndRevokesRefreshTokens() throws Exception {
        User teacher = saveUser("teacher@example.com", "Teacher User", UserRole.TEACHER);
        User student = saveStudent(teacher, "Locked Student", "student@example.com");
        loginAndGetRefreshCookie("student@example.com", "Password123");
        loginAndGetRefreshCookie("student@example.com", "Password123");
        String token = loginAndGetAccessToken("teacher@example.com", "Password123");
        cacheManager.getCache(CacheNames.ADMIN_DASHBOARD).put(CacheKeySupport.adminDashboard(), "stale");
        cacheManager.getCache(CacheNames.STUDENT_DASHBOARD)
                .put(CacheKeySupport.studentDashboard(student.getId()), "stale");

        assertThat(refreshTokenRepository.findAllByUserAndRevokedFalse(student)).hasSize(2);

        mockMvc.perform(post("/api/teacher/students/%d/lock".formatted(student.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Student locked successfully."))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.temporaryPassword").doesNotExist());

        User locked = userRepository.findById(student.getId()).orElseThrow();
        assertThat(locked.isLocked()).isTrue();
        assertThat(locked.getLockSource()).isEqualTo(LockSource.TEACHER);
        assertThat(locked.getLockedAt()).isNotNull();
        assertThat(refreshTokenRepository.findAllByUserAndRevokedFalse(locked)).isEmpty();
        assertThat(cacheManager.getCache(CacheNames.ADMIN_DASHBOARD).get(CacheKeySupport.adminDashboard())).isNull();
        assertThat(cacheManager.getCache(CacheNames.STUDENT_DASHBOARD)
                .get(CacheKeySupport.studentDashboard(student.getId()))).isNull();

        ArgumentCaptor<User> cancelled = ArgumentCaptor.forClass(User.class);
        verify(invitationCancellations).cancelPending(cancelled.capture());
        assertThat(cancelled.getValue().getId()).isEqualTo(student.getId());
    }

    @Test
    void teacherCannotUnlockAdminLockedStudent() throws Exception {
        User teacher = saveUser("teacher@example.com", "Teacher User", UserRole.TEACHER);
        User student = saveStudent(teacher, "Admin Locked", "student@example.com");
        student.setLocked(true);
        student.setLockedAt(OffsetDateTime.now());
        student.setLockSource(LockSource.ADMIN);
        userRepository.save(student);
        String token = loginAndGetAccessToken("teacher@example.com", "Password123");

        mockMvc.perform(post("/api/teacher/students/%d/unlock".formatted(student.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Student is locked by an administrator."));

        User unchanged = userRepository.findById(student.getId()).orElseThrow();
        assertThat(unchanged.isLocked()).isTrue();
        assertThat(unchanged.getLockSource()).isEqualTo(LockSource.ADMIN);
        assertThat(unchanged.getLockedAt()).isNotNull();
    }

    @Test
    void teacherCannotLockAdminLockedStudent() throws Exception {
        User teacher = saveUser("teacher@example.com", "Teacher User", UserRole.TEACHER);
        User student = saveStudent(teacher, "Admin Locked", "student@example.com");
        student.setLocked(true);
        student.setLockedAt(OffsetDateTime.now());
        student.setLockSource(LockSource.ADMIN);
        userRepository.save(student);
        String token = loginAndGetAccessToken("teacher@example.com", "Password123");

        mockMvc.perform(post("/api/teacher/students/%d/lock".formatted(student.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Student is locked by an administrator."));

        User unchanged = userRepository.findById(student.getId()).orElseThrow();
        assertThat(unchanged.isLocked()).isTrue();
        assertThat(unchanged.getLockSource()).isEqualTo(LockSource.ADMIN);
    }

    @Test
    void teacherCannotChangeLegacyLockedStudent() throws Exception {
        User teacher = saveUser("teacher@example.com", "Teacher User", UserRole.TEACHER);
        User student = saveStudent(teacher, "Legacy Locked", "student@example.com");
        jdbcTemplate.update("""
                update users set is_locked = true, locked_at = ?, lock_source = null where id = ?
                """, OffsetDateTime.now(), student.getId());
        String token = loginAndGetAccessToken("teacher@example.com", "Password123");

        mockMvc.perform(post("/api/teacher/students/%d/lock".formatted(student.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Student is locked by an administrator."));

        mockMvc.perform(post("/api/teacher/students/%d/unlock".formatted(student.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Student is locked by an administrator."));

        User unchanged = userRepository.findById(student.getId()).orElseThrow();
        assertThat(unchanged.isLocked()).isTrue();
        assertThat(unchanged.getLockSource()).isNull();
        assertThat(unchanged.getLockedAt()).isNotNull();
    }

    @Test
    void teacherUnlockOwnLockClearsSource() throws Exception {
        User teacher = saveUser("teacher@example.com", "Teacher User", UserRole.TEACHER);
        User student = saveStudent(teacher, "Teacher Locked", "student@example.com");
        student.setLocked(true);
        student.setLockedAt(OffsetDateTime.now());
        student.setLockSource(LockSource.TEACHER);
        userRepository.save(student);
        String token = loginAndGetAccessToken("teacher@example.com", "Password123");
        cacheManager.getCache(CacheNames.ADMIN_DASHBOARD).put(CacheKeySupport.adminDashboard(), "stale");

        mockMvc.perform(post("/api/teacher/students/%d/unlock".formatted(student.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Student unlocked successfully."));

        User unlocked = userRepository.findById(student.getId()).orElseThrow();
        assertThat(unlocked.isLocked()).isFalse();
        assertThat(unlocked.getLockSource()).isNull();
        assertThat(unlocked.getLockedAt()).isNull();
        assertThat(cacheManager.getCache(CacheNames.ADMIN_DASHBOARD).get(CacheKeySupport.adminDashboard())).isNull();
        verify(invitationCancellations, never()).cancelPending(any());
    }

    @Test
    void lockAndUnlockAreIdempotent() throws Exception {
        User teacher = saveUser("teacher@example.com", "Teacher User", UserRole.TEACHER);
        User student = saveStudent(teacher, "Repeat Student", "student@example.com");
        String token = loginAndGetAccessToken("teacher@example.com", "Password123");

        for (int attempt = 0; attempt < 2; attempt++) {
            mockMvc.perform(post("/api/teacher/students/%d/lock".formatted(student.getId()))
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.message").value("Student locked successfully."));
        }
        User locked = userRepository.findById(student.getId()).orElseThrow();
        assertThat(locked.isLocked()).isTrue();
        assertThat(locked.getLockSource()).isEqualTo(LockSource.TEACHER);
        verify(invitationCancellations, times(1)).cancelPending(any());

        for (int attempt = 0; attempt < 2; attempt++) {
            mockMvc.perform(post("/api/teacher/students/%d/unlock".formatted(student.getId()))
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.message").value("Student unlocked successfully."));
        }
        User unlocked = userRepository.findById(student.getId()).orElseThrow();
        assertThat(unlocked.isLocked()).isFalse();
        assertThat(unlocked.getLockSource()).isNull();
        assertThat(unlocked.getLockedAt()).isNull();
    }

    @Test
    void otherTeacherCannotLockOrUnlock() throws Exception {
        saveUser("teacher@example.com", "Teacher User", UserRole.TEACHER);
        User otherTeacher = saveUser("other.teacher@example.com", "Other Teacher", UserRole.TEACHER);
        User student = saveStudent(otherTeacher, "Other Student", "student@example.com");
        String token = loginAndGetAccessToken("teacher@example.com", "Password123");

        mockMvc.perform(post("/api/teacher/students/%d/lock".formatted(student.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Student not found."));

        mockMvc.perform(post("/api/teacher/students/%d/unlock".formatted(student.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Student not found."));

        mockMvc.perform(post("/api/teacher/students/999999/lock")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Student not found."));

        User unchanged = userRepository.findById(student.getId()).orElseThrow();
        assertThat(unchanged.isLocked()).isFalse();
        assertThat(unchanged.getLockSource()).isNull();
        verify(invitationCancellations, never()).cancelPending(any());
    }

    @Test
    void resendRotatesGenerationPasswordAndRevokesSessions() throws Exception {
        User teacher = saveUser("teacher@example.com", "Teacher User", UserRole.TEACHER);
        User student = saveStudent(teacher, "Student User", "student@example.com");
        UUID originalGeneration = student.getInvitationGeneration();
        String originalHash = student.getPasswordHash();
        loginAndGetRefreshCookie("student@example.com", "Password123");
        loginAndGetRefreshCookie("student@example.com", "Password123");
        String token = loginAndGetAccessToken("teacher@example.com", "Password123");

        mockMvc.perform(post("/api/teacher/students/%d/invitation/resend".formatted(student.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("QUEUED"))
                .andExpect(jsonPath("$.requestedAt").isNotEmpty())
                .andExpect(jsonPath("$.completedAt").value((Object) null))
                .andExpect(jsonPath("$.failureCode").value((Object) null))
                .andExpect(jsonPath("$.canResend").value(false))
                .andExpect(jsonPath("$.temporaryPassword").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.invitationGeneration").doesNotExist());

        User rotated = userRepository.findById(student.getId()).orElseThrow();
        assertThat(rotated.getInvitationGeneration()).isNotNull().isNotEqualTo(originalGeneration);
        assertThat(rotated.getPasswordHash()).isNotEqualTo(originalHash);
        assertThat(refreshTokenRepository.findAllByUserAndRevokedFalse(rotated)).isEmpty();

        ArgumentCaptor<User> studentCaptor = ArgumentCaptor.forClass(User.class);
        ArgumentCaptor<String> passwordCaptor = ArgumentCaptor.forClass(String.class);
        verify(mailService).sendStudentInvitation(studentCaptor.capture(), passwordCaptor.capture(),
                eq(rotated.getInvitationGeneration()), any(Instant.class));
        assertThat(studentCaptor.getValue().getId()).isEqualTo(student.getId());
        assertThat(passwordCaptor.getValue()).isNotBlank();
        assertThat(passwordEncoder.matches(passwordCaptor.getValue(), rotated.getPasswordHash())).isTrue();
        verify(invitationCancellations, never()).cancelPending(any());
    }

    @Test
    void resendPendingReturns409() throws Exception {
        User teacher = saveUser("teacher@example.com", "Teacher User", UserRole.TEACHER);
        User student = saveStudent(teacher, "Student User", "student@example.com");
        invitationJob(student, "READY", Instant.now().plusSeconds(3600), null);
        UUID originalGeneration = student.getInvitationGeneration();
        String originalHash = student.getPasswordHash();
        String token = loginAndGetAccessToken("teacher@example.com", "Password123");

        mockMvc.perform(post("/api/teacher/students/%d/invitation/resend".formatted(student.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Student invitation is already pending."));

        User unchanged = userRepository.findById(student.getId()).orElseThrow();
        assertThat(unchanged.getInvitationGeneration()).isEqualTo(originalGeneration);
        assertThat(unchanged.getPasswordHash()).isEqualTo(originalHash);
        verify(mailService, never()).sendStudentInvitation(any(), any(), any(), any());
    }

    @Test
    void resendSentWithin60SecondsReturns409() throws Exception {
        User teacher = saveUser("teacher@example.com", "Teacher User", UserRole.TEACHER);
        User student = saveStudent(teacher, "Student User", "student@example.com");
        invitationJob(student, "SUCCEEDED", Instant.now().plusSeconds(3600), Instant.now().minusSeconds(10));
        UUID originalGeneration = student.getInvitationGeneration();
        String originalHash = student.getPasswordHash();
        String token = loginAndGetAccessToken("teacher@example.com", "Password123");

        mockMvc.perform(post("/api/teacher/students/%d/invitation/resend".formatted(student.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Student invitation was sent recently."));

        User unchanged = userRepository.findById(student.getId()).orElseThrow();
        assertThat(unchanged.getInvitationGeneration()).isEqualTo(originalGeneration);
        assertThat(unchanged.getPasswordHash()).isEqualTo(originalHash);
        verify(mailService, never()).sendStudentInvitation(any(), any(), any(), any());
    }

    @Test
    void resendSentAfterCooldownSucceeds() throws Exception {
        User teacher = saveUser("teacher@example.com", "Teacher User", UserRole.TEACHER);
        User student = saveStudent(teacher, "Student User", "student@example.com");
        invitationJob(student, "SUCCEEDED", Instant.now().plusSeconds(3600), Instant.now().minusSeconds(120));
        UUID originalGeneration = student.getInvitationGeneration();
        String token = loginAndGetAccessToken("teacher@example.com", "Password123");

        mockMvc.perform(post("/api/teacher/students/%d/invitation/resend".formatted(student.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("QUEUED"));

        User rotated = userRepository.findById(student.getId()).orElseThrow();
        assertThat(rotated.getInvitationGeneration()).isNotNull().isNotEqualTo(originalGeneration);
        verify(mailService).sendStudentInvitation(any(), any(), eq(rotated.getInvitationGeneration()), any(Instant.class));
    }

    @Test
    void resendRejectsLockedInactiveOrOnboardedStudent() throws Exception {
        User teacher = saveUser("teacher@example.com", "Teacher User", UserRole.TEACHER);
        User locked = saveStudent(teacher, "Locked Student", "locked@example.com");
        locked.setLocked(true);
        locked.setLockedAt(OffsetDateTime.now());
        locked.setLockSource(LockSource.TEACHER);
        userRepository.save(locked);
        User inactive = saveStudent(teacher, "Inactive Student", "inactive@example.com");
        inactive.setActive(false);
        userRepository.save(inactive);
        User onboarded = saveStudent(teacher, "Onboarded Student", "onboarded@example.com");
        onboarded.setMustChangePassword(false);
        userRepository.save(onboarded);
        String token = loginAndGetAccessToken("teacher@example.com", "Password123");

        for (User student : new User[] {locked, inactive, onboarded}) {
            mockMvc.perform(post("/api/teacher/students/%d/invitation/resend".formatted(student.getId()))
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.message").value("Student invitation is not eligible for resend."));
        }

        for (User student : new User[] {locked, inactive, onboarded}) {
            User unchanged = userRepository.findById(student.getId()).orElseThrow();
            assertThat(unchanged.getInvitationGeneration()).isEqualTo(student.getInvitationGeneration());
        }
        verify(mailService, never()).sendStudentInvitation(any(), any(), any(), any());
        verify(invitationCancellations, never()).cancelPending(any());
    }

    @Test
    void otherTeacherCannotResend() throws Exception {
        saveUser("teacher@example.com", "Teacher User", UserRole.TEACHER);
        User otherTeacher = saveUser("other.teacher@example.com", "Other Teacher", UserRole.TEACHER);
        User student = saveStudent(otherTeacher, "Other Student", "student@example.com");
        String token = loginAndGetAccessToken("teacher@example.com", "Password123");

        mockMvc.perform(post("/api/teacher/students/%d/invitation/resend".formatted(student.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Student not found."));

        mockMvc.perform(post("/api/teacher/students/999999/invitation/resend")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Student not found."));

        verify(mailService, never()).sendStudentInvitation(any(), any(), any(), any());
    }

    @Test
    void correctEmailRotatesCredentialCancelsOldInvitationAndResends() throws Exception {
        User teacher = saveUser("teacher@example.com", "Teacher User", UserRole.TEACHER);
        User student = saveStudent(teacher, "Student User", "student@example.com");
        UUID originalGeneration = student.getInvitationGeneration();
        String originalHash = student.getPasswordHash();
        loginAndGetRefreshCookie("student@example.com", "Password123");
        String token = loginAndGetAccessToken("teacher@example.com", "Password123");

        mockMvc.perform(patch("/api/teacher/students/%d/email".formatted(student.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", " New.Student@Example.com "))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(student.getId()))
                .andExpect(jsonPath("$.email").value("new.student@example.com"))
                .andExpect(jsonPath("$.mustChangePassword").value(true))
                .andExpect(jsonPath("$.invitationDelivery.status").value("QUEUED"))
                .andExpect(jsonPath("$.invitationDelivery.canResend").value(false))
                .andExpect(jsonPath("$.temporaryPassword").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.invitationGeneration").doesNotExist());

        User corrected = userRepository.findById(student.getId()).orElseThrow();
        assertThat(corrected.getEmail()).isEqualTo("new.student@example.com");
        assertThat(corrected.getInvitationGeneration()).isNotNull().isNotEqualTo(originalGeneration);
        assertThat(corrected.getPasswordHash()).isNotEqualTo(originalHash);
        assertThat(refreshTokenRepository.findAllByUserAndRevokedFalse(corrected)).isEmpty();
        assertThat(userRepository.findByEmailIgnoreCase("student@example.com")).isEmpty();

        verify(invitationCancellations, times(1)).cancelPending(any());
        ArgumentCaptor<User> studentCaptor = ArgumentCaptor.forClass(User.class);
        ArgumentCaptor<String> passwordCaptor = ArgumentCaptor.forClass(String.class);
        verify(mailService).sendStudentInvitation(studentCaptor.capture(), passwordCaptor.capture(),
                eq(corrected.getInvitationGeneration()), any(Instant.class));
        assertThat(studentCaptor.getValue().getId()).isEqualTo(student.getId());
        assertThat(passwordEncoder.matches(passwordCaptor.getValue(), corrected.getPasswordHash())).isTrue();
    }

    @Test
    void correctEmailSameAddressIsNoOp() throws Exception {
        User teacher = saveUser("teacher@example.com", "Teacher User", UserRole.TEACHER);
        User student = saveStudent(teacher, "Student User", "student@example.com");
        UUID originalGeneration = student.getInvitationGeneration();
        String originalHash = student.getPasswordHash();
        when(deliveryService.deliveryByStudentIds(anyList())).thenReturn(Map.of(
                student.getId(), new TeacherStudentInvitationResponse(
                        "SENT", Instant.parse("2026-12-11T10:00:00Z"), Instant.parse("2026-12-11T10:01:00Z"),
                        null, false)));
        String token = loginAndGetAccessToken("teacher@example.com", "Password123");

        mockMvc.perform(patch("/api/teacher/students/%d/email".formatted(student.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", " Student@Example.com "))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("student@example.com"))
                .andExpect(jsonPath("$.invitationDelivery.status").value("SENT"))
                .andExpect(jsonPath("$.invitationDelivery.completedAt").value("2026-12-11T10:01:00Z"));

        User unchanged = userRepository.findById(student.getId()).orElseThrow();
        assertThat(unchanged.getInvitationGeneration()).isEqualTo(originalGeneration);
        assertThat(unchanged.getPasswordHash()).isEqualTo(originalHash);
        verify(mailService, never()).sendStudentInvitation(any(), any(), any(), any());
        verify(invitationCancellations, never()).cancelPending(any());
    }

    @Test
    void correctEmailRejectsDuplicateLockedInactiveOrOnboarded() throws Exception {
        User teacher = saveUser("teacher@example.com", "Teacher User", UserRole.TEACHER);
        saveStudent(teacher, "Existing Student", "taken@example.com");
        User duplicate = saveStudent(teacher, "Duplicate Student", "duplicate@example.com");
        User locked = saveStudent(teacher, "Locked Student", "locked@example.com");
        locked.setLocked(true);
        locked.setLockedAt(OffsetDateTime.now());
        locked.setLockSource(LockSource.TEACHER);
        userRepository.save(locked);
        User inactive = saveStudent(teacher, "Inactive Student", "inactive@example.com");
        inactive.setActive(false);
        userRepository.save(inactive);
        User onboarded = saveStudent(teacher, "Onboarded Student", "onboarded@example.com");
        onboarded.setMustChangePassword(false);
        userRepository.save(onboarded);
        String token = loginAndGetAccessToken("teacher@example.com", "Password123");

        mockMvc.perform(patch("/api/teacher/students/%d/email".formatted(duplicate.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", "Taken@Example.com"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Email is already registered."));

        for (User student : new User[] {locked, inactive, onboarded}) {
            mockMvc.perform(patch("/api/teacher/students/%d/email".formatted(student.getId()))
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("email", "new-" + student.getEmail()))))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.message").value("Student invitation is not eligible for correction."));
        }

        for (User student : new User[] {duplicate, locked, inactive, onboarded}) {
            User unchanged = userRepository.findById(student.getId()).orElseThrow();
            assertThat(unchanged.getEmail()).isEqualTo(student.getEmail());
            assertThat(unchanged.getInvitationGeneration()).isEqualTo(student.getInvitationGeneration());
        }
        verify(mailService, never()).sendStudentInvitation(any(), any(), any(), any());
        verify(invitationCancellations, never()).cancelPending(any());
    }

    @Test
    void otherTeacherCannotCorrectEmail() throws Exception {
        saveUser("teacher@example.com", "Teacher User", UserRole.TEACHER);
        User otherTeacher = saveUser("other.teacher@example.com", "Other Teacher", UserRole.TEACHER);
        User student = saveStudent(otherTeacher, "Other Student", "student@example.com");
        String token = loginAndGetAccessToken("teacher@example.com", "Password123");

        mockMvc.perform(patch("/api/teacher/students/%d/email".formatted(student.getId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", "new@example.com"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Student not found."));

        verify(mailService, never()).sendStudentInvitation(any(), any(), any(), any());
    }

    private void invitationJob(User student, String state, Instant expiresAt, Instant completedAt) {
        jdbcTemplate.update("""
                insert into background_jobs(id,queue,type,payload_version,dedupe_key,payload,max_attempts,
                    state,expires_at,completed_at)
                values (?, 'MAIL_AUTH', 'STUDENT_INVITATION_MAIL', 1, ?, CAST('{}' AS JSON), 3, ?, ?, ?)
                """, UUID.randomUUID(),
                StudentInvitationCancellationService.dedupeKey(student.getId(), student.getInvitationGeneration()),
                state,
                expiresAt == null ? null : Timestamp.from(expiresAt),
                completedAt == null ? null : Timestamp.from(completedAt));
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

    private User saveStudent(User teacher, String fullName, String email) {
        User student = new User();
        student.setEmail(email.toLowerCase());
        student.setFullName(fullName);
        student.setPasswordHash(passwordEncoder.encode("Password123"));
        student.setRole(UserRole.STUDENT);
        student.setActive(true);
        student.setLocked(false);
        student.setMustChangePassword(true);
        student.setAccountOrigin(AccountOrigin.TEACHER_CREATED);
        student.setOwnerTeacher(teacher);
        student.setInvitationGeneration(UUID.randomUUID());
        return userRepository.save(student);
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
}
