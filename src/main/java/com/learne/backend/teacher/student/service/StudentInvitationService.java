package com.learne.backend.teacher.student.service;

import com.learne.backend.admin.user.service.TemporaryPasswordGenerator;
import com.learne.backend.auth.session.service.RefreshTokenService;
import com.learne.backend.cache.CacheInvalidationService;
import com.learne.backend.domain.auth.AccountIdentityRules;
import com.learne.backend.domain.auth.User;
import com.learne.backend.domain.auth.UserRepository;
import com.learne.backend.shared.api.ApiException;
import com.learne.backend.teacher.student.dto.TeacherStudentInvitationResponse;
import com.learne.backend.teacher.student.dto.TeacherStudentResponse;
import com.learne.backend.teacher.student.dto.UpdateTeacherStudentEmailRequest;
import com.learne.backend.teacher.student.repository.TeacherStudentRepository;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Rotating invitation credentials for teacher-owned students, including email correction. */
@Service
public class StudentInvitationService {
    static final Duration INVITATION_TTL = Duration.ofHours(24);
    static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);
    private static final Set<String> PENDING_STATES = Set.of("READY", "RUNNING", "RETRY_WAIT");

    private final TeacherStudentRepository students;
    private final UserRepository users;
    private final JdbcTemplate jdbc;
    private final TemporaryPasswordGenerator temporaryPasswords;
    private final PasswordEncoder passwordEncoder;
    private final StudentInvitationMailService mail;
    private final StudentInvitationDeliveryService deliveries;
    private final StudentInvitationCancellationService invitationCancellations;
    private final RefreshTokenService refreshTokens;
    private final CacheInvalidationService cacheInvalidation;

    public StudentInvitationService(
            TeacherStudentRepository students,
            UserRepository users,
            JdbcTemplate jdbc,
            TemporaryPasswordGenerator temporaryPasswords,
            PasswordEncoder passwordEncoder,
            StudentInvitationMailService mail,
            StudentInvitationDeliveryService deliveries,
            StudentInvitationCancellationService invitationCancellations,
            RefreshTokenService refreshTokens,
            CacheInvalidationService cacheInvalidation) {
        this.students = students;
        this.users = users;
        this.jdbc = jdbc;
        this.temporaryPasswords = temporaryPasswords;
        this.passwordEncoder = passwordEncoder;
        this.mail = mail;
        this.deliveries = deliveries;
        this.invitationCancellations = invitationCancellations;
        this.refreshTokens = refreshTokens;
        this.cacheInvalidation = cacheInvalidation;
    }

    /**
     * Rotates the invitation credential of an eligible owned student and queues a fresh mail job.
     * Pending or recently sent invitations are rejected so a single student never receives a burst.
     */
    @Transactional
    public TeacherStudentInvitationResponse resend(User currentTeacher, long studentId) {
        User student = requireOwnedStudentForUpdate(currentTeacher, studentId);
        if (!eligible(student)) {
            throw new ApiException(HttpStatus.CONFLICT, "Student invitation is not eligible for resend.");
        }
        Instant now = Instant.now();
        InvitationJob job = currentJob(student);
        if (job != null && pending(job.state()) && !expired(job.expiresAt(), now)) {
            throw new ApiException(HttpStatus.CONFLICT, "Student invitation is already pending.");
        }
        if (job != null && "SUCCEEDED".equals(job.state()) && job.completedAt() != null
                && job.completedAt().isAfter(now.minus(RESEND_COOLDOWN))) {
            throw new ApiException(HttpStatus.CONFLICT, "Student invitation was sent recently.");
        }

        rotate(student, now);
        return queued(now);
    }

    /**
     * Corrects an owned student's address, cancels the old generation's queued mail, and sends a
     * fresh credential to the new address. A same-address correction is a read-only no-op.
     */
    @Transactional
    public TeacherStudentResponse correctEmail(
            User currentTeacher, long studentId, UpdateTeacherStudentEmailRequest request) {
        User student = requireOwnedStudentForUpdate(currentTeacher, studentId);
        if (!eligible(student)) {
            throw new ApiException(HttpStatus.CONFLICT, "Student invitation is not eligible for correction.");
        }
        String email = AccountIdentityRules.requireEmail(request.email());
        if (student.getEmail().equalsIgnoreCase(email)) {
            return summary(student);
        }
        if (users.findByEmailIgnoreCase(email).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "Email is already registered.");
        }

        // The old job must stop before the address is reassigned to another account.
        invitationCancellations.cancelPending(student);
        Instant now = Instant.now();
        try {
            student.setEmail(email);
            rotate(student, now);
        } catch (DataIntegrityViolationException exception) {
            throw new ApiException(HttpStatus.CONFLICT, "Email is already registered.");
        }
        cacheInvalidation.evictAdminDashboard();
        return TeacherStudentService.toResponse(student, queued(now));
    }

    private void rotate(User student, Instant now) {
        String password = temporaryPasswords.generate();
        UUID generation = UUID.randomUUID();
        student.setPasswordHash(passwordEncoder.encode(password));
        student.setInvitationGeneration(generation);
        students.saveAndFlush(student);
        refreshTokens.revokeAllActiveTokens(student);
        mail.sendStudentInvitation(student, password, generation, now.plus(INVITATION_TTL));
    }

    private TeacherStudentResponse summary(User student) {
        TeacherStudentInvitationResponse delivery = deliveries
                .deliveryByStudentIds(List.of(student.getId()))
                .getOrDefault(student.getId(), TeacherStudentService.NOT_REQUESTED);
        return TeacherStudentService.toResponse(student, delivery);
    }

    private User requireOwnedStudentForUpdate(User currentTeacher, long studentId) {
        return students.findOwnedStudentForUpdate(studentId, currentTeacher.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Student not found."));
    }

    private InvitationJob currentJob(User student) {
        if (student.getInvitationGeneration() == null) return null;
        List<InvitationJob> rows = jdbc.query("""
                SELECT state,expires_at,completed_at FROM background_jobs
                WHERE dedupe_key=? AND type='STUDENT_INVITATION_MAIL'
                """, (rs, rowNum) -> new InvitationJob(rs.getString("state"),
                        instant(rs.getObject("expires_at")), instant(rs.getObject("completed_at"))),
                StudentInvitationCancellationService.dedupeKey(
                        student.getId(), student.getInvitationGeneration()));
        return rows.isEmpty() ? null : rows.getFirst();
    }

    private static boolean eligible(User student) {
        return student.isActive() && !student.isLocked() && student.isMustChangePassword();
    }

    private static boolean pending(String state) {
        return PENDING_STATES.contains(state == null ? "" : state);
    }

    private static boolean expired(Instant deadline, Instant now) {
        return deadline != null && !deadline.isAfter(now);
    }

    private static Instant instant(Object value) {
        if (value == null) return null;
        if (value instanceof Timestamp timestamp) return timestamp.toInstant();
        if (value instanceof OffsetDateTime timestamp) return timestamp.toInstant();
        if (value instanceof Instant instant) return instant;
        throw new IllegalStateException("Invalid invitation job timestamp");
    }

    private static TeacherStudentInvitationResponse queued(Instant requestedAt) {
        return new TeacherStudentInvitationResponse("QUEUED", requestedAt, null, null, false);
    }

    private record InvitationJob(String state, Instant expiresAt, Instant completedAt) {
    }
}
