package com.learne.backend.mail;

import static org.assertj.core.api.Assertions.assertThat;

import com.learne.backend.domain.auth.AccountOrigin;
import com.learne.backend.domain.auth.User;
import com.learne.backend.domain.auth.UserRepository;
import com.learne.backend.domain.auth.UserRole;
import com.learne.backend.jobs.crypto.JobPayloadCipher;
import com.learne.backend.jobs.model.JobType;
import com.learne.backend.jobs.model.QueueName;
import com.learne.backend.jobs.service.JobMaintenanceService;
import com.learne.backend.mail.service.MailPayloadCodec;
import com.learne.backend.teacher.student.dto.CreateTeacherStudentRequest;
import com.learne.backend.teacher.student.dto.TeacherStudentResponse;
import com.learne.backend.teacher.student.service.StudentInvitationCancellationService;
import com.learne.backend.teacher.student.service.StudentInvitationDeliveryService;
import com.learne.backend.teacher.student.service.TeacherStudentService;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Native PostgreSQL coverage for the student invitation job, maintenance, and delivery reads. */
class StudentInvitationIT extends MailPostgresTestSupport {
    @Autowired TeacherStudentService teacherStudents;
    @Autowired StudentInvitationDeliveryService deliveries;
    @Autowired JobMaintenanceService maintenance;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder passwords;
    @Autowired MailPayloadCodec codec;
    @Autowired JobPayloadCipher cipher;

    @Test
    void createEnqueuesOneEncryptedStudentInvitationJob() {
        Instant before = Instant.now();
        User teacher = teacher("teacher@example.test");
        User student = createStudent(teacher, "student@example.test");

        assertThat(jdbc.queryForObject("select count(*) from background_jobs", Long.class)).isEqualTo(1);
        var lease = store.claim(QueueName.MAIL_AUTH,
                Map.of(JobType.STUDENT_INVITATION_MAIL, Set.of(1)), Duration.ofSeconds(30)).orElseThrow();
        var payload = codec.decode(lease.type(), lease.payloadJson());
        assertThat(payload.recipientUserId()).isEqualTo(student.getId());
        assertThat(payload.recipientEmail()).isEqualTo("student@example.test");
        assertThat(payload.generation()).isEqualTo(student.getInvitationGeneration().toString());
        assertThat(payload.expiresAt()).isBetween(before.plusSeconds(86400),
                Instant.now().plusSeconds(86400));
        assertThat(jdbc.queryForObject("select dedupe_key from background_jobs where id=?", String.class, lease.jobId()))
                .isEqualTo(StudentInvitationCancellationService.dedupeKey(
                        student.getId(), student.getInvitationGeneration()));

        byte[] secret = cipher.decrypt(lease.jobId(), lease.type(), payload.generation(), lease.secret());
        try {
            assertThat(passwords.matches(new String(secret, StandardCharsets.UTF_8), student.getPasswordHash()))
                    .isTrue();
        } finally {
            Arrays.fill(secret, (byte) 0);
        }
    }

    @Test
    void pendingJobIsSkippedByLockAndResendWorksAfterUnlock() {
        User teacher = teacher("teacher@example.test");
        User student = createStudent(teacher, "student@example.test");
        UUID originalGeneration = student.getInvitationGeneration();

        teacherStudents.lock(teacher, student.getId());
        assertThat(jobState(student)).isEqualTo("SKIPPED");
        assertThat(jdbc.queryForObject("select last_error_code from background_jobs where dedupe_key=?",
                String.class, dedupeKey(student))).isEqualTo("INVITATION_CANCELLED");

        teacherStudents.unlock(teacher, student.getId());
        var resent = teacherStudents.resend(teacher, student.getId());

        assertThat(resent.status()).isEqualTo("QUEUED");
        User rotated = users.findById(student.getId()).orElseThrow();
        assertThat(rotated.getInvitationGeneration()).isNotEqualTo(originalGeneration);
        assertThat(jdbc.queryForObject("select count(*) from background_jobs", Long.class)).isEqualTo(2);
        assertThat(jobState(rotated)).isEqualTo("READY");
    }

    @Test
    void expiredJobBecomesDeadInMaintenance() {
        User teacher = teacher("teacher@example.test");
        User student = createStudent(teacher, "student@example.test");
        jdbc.update("update background_jobs set expires_at=clock_timestamp()-interval '1 second'");

        var counts = maintenance.maintain();

        assertThat(counts.expired()).isEqualTo(1);
        var job = jdbc.queryForMap("select state,last_error_code,completed_at,secret_key_id,secret_nonce,secret_ciphertext "
                + "from background_jobs where dedupe_key=?", dedupeKey(student));
        assertThat(job).containsEntry("state", "DEAD").containsEntry("last_error_code", "JOB_EXPIRED");
        assertThat(job.get("completed_at")).isNotNull();
        assertThat(job.get("secret_key_id")).isNull();
        assertThat(job.get("secret_nonce")).isNull();
        assertThat(job.get("secret_ciphertext")).isNull();
        assertThat(teacherStudents.resend(teacher, student.getId()).status()).isEqualTo("QUEUED");
    }

    @Test
    void deliveryByStudentIdsReturnsExpectedStates() {
        User teacher = teacher("teacher@example.test");
        User queued = createStudent(teacher, "queued@example.test");
        User sent = createStudent(teacher, "sent@example.test");
        User failed = createStudent(teacher, "failed@example.test");
        User cooledDown = createStudent(teacher, "cooled@example.test");

        jdbc.update("update background_jobs set state='SUCCEEDED', completed_at=clock_timestamp()-interval '10 seconds' "
                + "where dedupe_key=?", dedupeKey(sent));
        jdbc.update("update background_jobs set state='DEAD', completed_at=clock_timestamp()-interval '5 minutes' "
                + "where dedupe_key=?", dedupeKey(failed));
        jdbc.update("update background_jobs set state='SUCCEEDED', completed_at=clock_timestamp()-interval '2 minutes' "
                + "where dedupe_key=?", dedupeKey(cooledDown));

        var result = deliveries.deliveryByStudentIds(
                List.of(queued.getId(), sent.getId(), failed.getId(), cooledDown.getId()));

        assertThat(result).hasSize(4);
        assertThat(result.get(queued.getId()).status()).isEqualTo("QUEUED");
        assertThat(result.get(queued.getId()).canResend()).isFalse();
        assertThat(result.get(sent.getId()).status()).isEqualTo("SENT");
        assertThat(result.get(sent.getId()).canResend()).isFalse();
        assertThat(result.get(failed.getId()).status()).isEqualTo("FAILED");
        assertThat(result.get(failed.getId()).canResend()).isTrue();
        assertThat(result.get(cooledDown.getId()).status()).isEqualTo("SENT");
        assertThat(result.get(cooledDown.getId()).canResend()).isTrue();
        assertThat(deliveries.deliveryByStudentIds(List.of())).isEmpty();
    }

    private User teacher(String email) {
        User teacher = new User();
        teacher.setEmail(email);
        teacher.setFullName("Teacher User");
        teacher.setPasswordHash(passwords.encode("Password123"));
        teacher.setRole(UserRole.TEACHER);
        teacher.setActive(true);
        teacher.setLocked(false);
        teacher.setMustChangePassword(false);
        return users.save(teacher);
    }

    private User createStudent(User teacher, String email) {
        TeacherStudentResponse response = teacherStudents.create(teacher,
                new CreateTeacherStudentRequest("Student User", email));
        User student = users.findById(response.id()).orElseThrow();
        assertThat(student.getRole()).isEqualTo(UserRole.STUDENT);
        assertThat(student.getAccountOrigin()).isEqualTo(AccountOrigin.TEACHER_CREATED);
        assertThat(student.getInvitationGeneration()).isNotNull();
        return student;
    }

    private String dedupeKey(User student) {
        return StudentInvitationCancellationService.dedupeKey(student.getId(), student.getInvitationGeneration());
    }

    private String jobState(User student) {
        return jdbc.queryForObject("select state from background_jobs where dedupe_key=?",
                String.class, dedupeKey(student));
    }
}
