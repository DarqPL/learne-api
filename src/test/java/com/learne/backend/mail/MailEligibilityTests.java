package com.learne.backend.mail;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.learne.backend.jobs.service.RetryableJobException;
import com.learne.backend.mail.model.*;
import com.learne.backend.mail.service.MailEligibilityService;
import com.learne.backend.mail.service.MailEligibilityService.Result;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

class MailEligibilityTests {
    static final Instant NOW = Instant.parse("2026-10-18T00:00:00Z");
    static final String GENERATION = "11111111-1111-1111-1111-111111111111";
    final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    final PlatformTransactionManager manager = mock(PlatformTransactionManager.class);

    MailEligibilityService service() {
        when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        return new MailEligibilityService(jdbc, manager, new BCryptPasswordEncoder(), Clock.fixed(NOW, ZoneOffset.UTC));
    }

    static MailPayload auth(MailTemplate template, long seconds) {
        return new MailPayload(template == MailTemplate.REGISTRATION_OTP ? 0 : 7, "student@example.test", "Student",
                template, template == MailTemplate.PASSWORD_RESET ? "42" : GENERATION,
                NOW.plusSeconds(seconds), null, null, null, null, null, Map.of());
    }

    @Test void twentyNineSecondsSkipsBeforeAnyDatabaseRead() {
        assertThat(service().check(auth(MailTemplate.REGISTRATION_OTP, 29))).isEqualTo(Result.CODE_EXPIRED);
        verifyNoInteractions(jdbc);
    }

    @Test void thirtySecondsIsEligibleAndAttemptFourAllowedButFiveSkipped() {
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenReturn(List.of(Map.of(
                "mail_generation", UUID.fromString(GENERATION), "expires_at", java.sql.Timestamp.from(NOW.plusSeconds(30)), "attempts", 4)));
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), any(Object[].class))).thenReturn(false);
        var service = service();
        assertThat(service.check(auth(MailTemplate.REGISTRATION_OTP, 30))).isEqualTo(Result.ALLOW);
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenReturn(List.of(Map.of(
                "mail_generation", UUID.fromString(GENERATION), "expires_at", java.sql.Timestamp.from(NOW.plusSeconds(30)), "attempts", 5)));
        assertThat(service.check(auth(MailTemplate.REGISTRATION_OTP, 30))).isEqualTo(Result.VERIFICATION_ATTEMPTS_EXHAUSTED);
    }

    @Test void databaseFailureIsSanitizedRetryableNotMissingRecipient() {
        when(jdbc.queryForList(anyString(), any(Object[].class)))
                .thenThrow(new DataAccessResourceFailureException("private SQL and email and hash"));
        assertThatThrownBy(() -> service().check(auth(MailTemplate.PASSWORD_RESET, 300)))
                .isInstanceOf(RetryableJobException.class).hasMessage("MAIL_ELIGIBILITY_UNAVAILABLE").hasNoCause();
    }

    private static final UUID GENERATION_ID = UUID.fromString(GENERATION);
    private static final byte[] TEMPORARY_PASSWORD = "temporary-password".getBytes(java.nio.charset.StandardCharsets.UTF_8);

    private static Map<String, Object> user(String role, Boolean active, Boolean locked, Boolean mustChange, Object generation) {
        var row = new HashMap<String, Object>();
        row.put("id", 7L); row.put("email", "student@example.test"); row.put("role", role);
        row.put("is_active", active); row.put("is_locked", locked);
        row.put("must_change_password", mustChange); row.put("invitation_generation", generation);
        return row;
    }
    private static final Map<String, Object> ELIGIBLE_STUDENT = user("STUDENT", true, false, true, GENERATION_ID);
    private static final Map<String, Object> ELIGIBLE_TEACHER = user("TEACHER", true, false, true, GENERATION_ID);

    /** Arguments bound to the password-hash lookup, in call order: (user id, generation, role, normalized email). */
    private final List<Object[]> passwordLookups = new ArrayList<>();

    /** Answers each statement by its SQL, like the real database: the users lookup never returns a password hash row. */
    private void database(Map<String, Object> userRow, String passwordHash) {
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenAnswer(invocation -> {
            String query = invocation.getArgument(0);
            if (!query.contains("password_hash")) return userRow == null ? List.of() : List.of(userRow);
            passwordLookups.add((Object[]) invocation.getRawArguments()[1]);
            return passwordHash == null ? List.of() : List.of(Map.of("password_hash", passwordHash));
        });
    }

    @Test void studentInvitationRequiresStudentRoleActiveUnlockedMustChangeAndMatchingGeneration() {
        var payload = auth(MailTemplate.STUDENT_INVITATION, 3600);
        database(ELIGIBLE_STUDENT, null);
        assertThat(service().check(payload)).isEqualTo(Result.ALLOW);
        // Password already changed, generation replaced by a resend, or flag missing: never deliver the old secret.
        for (var row : List.of(user("STUDENT", true, false, false, GENERATION_ID),
                user("STUDENT", true, false, true, UUID.randomUUID()), user("STUDENT", true, false, null, GENERATION_ID))) {
            database(row, null);
            assertThat(service().check(payload)).isEqualTo(Result.GENERATION_STALE);
        }
        for (var row : List.of(user("STUDENT", true, true, true, GENERATION_ID), user("STUDENT", false, false, true, GENERATION_ID),
                user("STUDENT", null, null, true, GENERATION_ID), user("TEACHER", true, false, true, GENERATION_ID),
                user("ADMIN", true, false, true, GENERATION_ID))) {
            database(row, null);
            assertThat(service().check(payload)).isEqualTo(Result.RECIPIENT_UNAVAILABLE);
        }
        database(null, null);
        assertThat(service().check(payload)).isEqualTo(Result.RECIPIENT_UNAVAILABLE);
        database(ELIGIBLE_STUDENT, null);
        assertThat(service().check(auth(MailTemplate.STUDENT_INVITATION, 29))).isEqualTo(Result.CODE_EXPIRED);
        assertThat(service().check(MailEligibilityTests.auth(MailTemplate.STUDENT_INVITATION, 30))).isEqualTo(Result.ALLOW);
    }

    @Test void studentInvitationWrongRoleIsUnavailable() {
        var student = auth(MailTemplate.STUDENT_INVITATION, 3600);
        var teacher = auth(MailTemplate.TEACHER_INVITATION, 3600);
        String hash = new BCryptPasswordEncoder().encode("temporary-password");
        var service = service();
        // The role comes from the template: a teacher row is never invited as a student, and the reverse.
        database(ELIGIBLE_TEACHER, hash);
        assertThat(service.check(student)).isEqualTo(Result.RECIPIENT_UNAVAILABLE);
        assertThat(service.checkInvitationPassword(student, TEMPORARY_PASSWORD)).isEqualTo(Result.RECIPIENT_UNAVAILABLE);
        database(ELIGIBLE_STUDENT, hash);
        assertThat(service.check(teacher)).isEqualTo(Result.RECIPIENT_UNAVAILABLE);
        assertThat(service.checkInvitationPassword(teacher, TEMPORARY_PASSWORD)).isEqualTo(Result.RECIPIENT_UNAVAILABLE);
        // No password hash is read while the recipient has the wrong role.
        var queries = ArgumentCaptor.forClass(String.class);
        verify(jdbc, times(4)).queryForList(queries.capture(), any(Object[].class));
        assertThat(queries.getAllValues()).noneMatch(query -> query.contains("password_hash"));
        assertThat(passwordLookups).isEmpty();
        // The password comparison itself is bound to the template's role and the recipient's normalized email.
        database(ELIGIBLE_STUDENT, hash);
        assertThat(service.checkInvitationPassword(student, TEMPORARY_PASSWORD)).isEqualTo(Result.ALLOW);
        database(ELIGIBLE_TEACHER, hash);
        assertThat(service.checkInvitationPassword(teacher, TEMPORARY_PASSWORD)).isEqualTo(Result.ALLOW);
        assertThat(passwordLookups).hasSize(2);
        assertThat(passwordLookups.get(0)).containsExactly(7L, GENERATION_ID, "STUDENT", "student@example.test");
        assertThat(passwordLookups.get(1)).containsExactly(7L, GENERATION_ID, "TEACHER", "student@example.test");
    }

    @Test void studentInvitationWrongPasswordIsStale() {
        var student = auth(MailTemplate.STUDENT_INVITATION, 3600);
        var encoder = new BCryptPasswordEncoder();
        var service = service();
        database(ELIGIBLE_STUDENT, encoder.encode("temporary-password"));
        assertThat(service.checkInvitationPassword(student, TEMPORARY_PASSWORD)).isEqualTo(Result.ALLOW);
        assertThat(service.checkInvitationPassword(student, "wrong".getBytes(java.nio.charset.StandardCharsets.UTF_8))).isEqualTo(Result.GENERATION_STALE);
        // The hash was replaced by a resend, or the student already changed the password.
        database(ELIGIBLE_STUDENT, encoder.encode("rotated-password"));
        assertThat(service.checkInvitationPassword(student, TEMPORARY_PASSWORD)).isEqualTo(Result.GENERATION_STALE);
        database(ELIGIBLE_STUDENT, null);
        assertThat(service.checkInvitationPassword(student, TEMPORARY_PASSWORD)).isEqualTo(Result.GENERATION_STALE);
        assertThat(service.checkInvitationPassword(auth(MailTemplate.STUDENT_INVITATION, 29), TEMPORARY_PASSWORD)).isEqualTo(Result.CODE_EXPIRED);
        // The caller's secret buffer is never modified.
        assertThat(TEMPORARY_PASSWORD).containsExactly("temporary-password".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    @Test void invitationPasswordCheckOnlyAcceptsInvitationTemplatesWithASecret() {
        var service = service();
        for (var template : List.of(MailTemplate.REGISTRATION_OTP, MailTemplate.PASSWORD_RESET)) {
            assertThatThrownBy(() -> service.checkInvitationPassword(auth(template, 3600), TEMPORARY_PASSWORD))
                    .as(template.name()).isInstanceOf(IllegalArgumentException.class).hasMessage("Invalid invitation secret").hasNoCause();
        }
        for (byte[] invalid : new byte[][]{null, new byte[0], new byte[4097]}) {
            assertThatThrownBy(() -> service.checkInvitationPassword(auth(MailTemplate.STUDENT_INVITATION, 3600), invalid))
                    .isInstanceOf(IllegalArgumentException.class).hasMessage("Invalid invitation secret").hasNoCause();
        }
        verifyNoInteractions(jdbc);
    }
}
