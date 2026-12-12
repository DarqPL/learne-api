package com.learne.backend.teacher.student.service;

import com.learne.backend.admin.user.service.TemporaryPasswordGenerator;
import com.learne.backend.auth.session.service.RefreshTokenService;
import com.learne.backend.cache.CacheInvalidationService;
import com.learne.backend.domain.auth.AccountIdentityRules;
import com.learne.backend.domain.auth.AccountOrigin;
import com.learne.backend.domain.auth.LockSource;
import com.learne.backend.domain.auth.User;
import com.learne.backend.domain.auth.UserRepository;
import com.learne.backend.domain.auth.UserRole;
import com.learne.backend.shared.api.ApiException;
import com.learne.backend.shared.pagination.NumberedPageResponse;
import com.learne.backend.teacher.student.dto.CreateTeacherStudentRequest;
import com.learne.backend.teacher.student.dto.TeacherStudentInvitationResponse;
import com.learne.backend.teacher.student.dto.TeacherStudentResponse;
import com.learne.backend.teacher.student.dto.UpdateTeacherStudentEmailRequest;
import com.learne.backend.teacher.student.repository.TeacherStudentRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TeacherStudentService {
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_QUERY_LENGTH = 100;
    private static final Duration INVITATION_TTL = Duration.ofHours(24);
    static final TeacherStudentInvitationResponse NOT_REQUESTED =
            new TeacherStudentInvitationResponse("NOT_REQUESTED", null, null, null, false);

    private final TeacherStudentRepository students;
    private final UserRepository users;
    private final TemporaryPasswordGenerator temporaryPasswords;
    private final PasswordEncoder passwordEncoder;
    private final StudentInvitationMailService mail;
    private final StudentInvitationDeliveryService deliveries;
    private final StudentInvitationCancellationService invitationCancellations;
    private final RefreshTokenService refreshTokens;
    private final CacheInvalidationService cacheInvalidation;
    private final StudentInvitationService invitations;

    public TeacherStudentService(
            TeacherStudentRepository students,
            UserRepository users,
            TemporaryPasswordGenerator temporaryPasswords,
            PasswordEncoder passwordEncoder,
            StudentInvitationMailService mail,
            StudentInvitationDeliveryService deliveries,
            StudentInvitationCancellationService invitationCancellations,
            RefreshTokenService refreshTokens,
            CacheInvalidationService cacheInvalidation,
            StudentInvitationService invitations) {
        this.students = students;
        this.users = users;
        this.temporaryPasswords = temporaryPasswords;
        this.passwordEncoder = passwordEncoder;
        this.mail = mail;
        this.deliveries = deliveries;
        this.invitationCancellations = invitationCancellations;
        this.refreshTokens = refreshTokens;
        this.cacheInvalidation = cacheInvalidation;
        this.invitations = invitations;
    }

    @Transactional
    public TeacherStudentResponse create(User currentTeacher, CreateTeacherStudentRequest request) {
        String fullName = AccountIdentityRules.requireFullName(request.fullName());
        String email = AccountIdentityRules.requireEmail(request.email());
        User teacher = users.findById(currentTeacher.getId())
                .filter(candidate -> candidate.getRole() == UserRole.TEACHER)
                .filter(candidate -> candidate.isActive() && !candidate.isLocked())
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN,
                        "Teacher account is not allowed to create students."));
        if (users.findByEmailIgnoreCase(email).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "Email is already registered.");
        }

        String temporaryPassword = temporaryPasswords.generate();
        UUID generation = UUID.randomUUID();
        User student = new User();
        student.setEmail(email);
        student.setFullName(fullName);
        student.setPasswordHash(passwordEncoder.encode(temporaryPassword));
        student.setRole(UserRole.STUDENT);
        student.setActive(true);
        student.setLocked(false);
        student.setMustChangePassword(true);
        student.setAccountOrigin(AccountOrigin.TEACHER_CREATED);
        student.setOwnerTeacher(teacher);
        student.setInvitationGeneration(generation);

        User saved;
        try {
            saved = students.saveAndFlush(student);
        } catch (DataIntegrityViolationException exception) {
            throw new ApiException(HttpStatus.CONFLICT, "Email is already registered.");
        }

        Instant requestedAt = Instant.now();
        mail.sendStudentInvitation(saved, temporaryPassword, generation, requestedAt.plus(INVITATION_TTL));
        cacheInvalidation.evictAdminDashboard();
        return toResponse(saved, new TeacherStudentInvitationResponse("QUEUED", requestedAt, null, null, false));
    }

    @Transactional(readOnly = true)
    public NumberedPageResponse<TeacherStudentResponse> list(User currentTeacher, int page, int size, String q) {
        int normalizedPage = Math.max(0, page);
        int normalizedSize = size < 1 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
        Page<User> result = students.findOwnedStudents(currentTeacher.getId(), normalizeQuery(q),
                PageRequest.of(normalizedPage, normalizedSize));
        List<Long> ids = result.getContent().stream().map(User::getId).toList();
        Map<Long, TeacherStudentInvitationResponse> deliveryByStudent =
                ids.isEmpty() ? Map.of() : deliveries.deliveryByStudentIds(ids);
        List<TeacherStudentResponse> content = result.getContent().stream()
                .map(student -> toResponse(student, deliveryByStudent.getOrDefault(student.getId(), NOT_REQUESTED)))
                .toList();
        return new NumberedPageResponse<>(content, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    @Transactional
    public void lock(User currentTeacher, long studentId) {
        User student = requireOwnedStudentForUpdate(currentTeacher, studentId);
        if (student.isLocked()) {
            if (student.getLockSource() == LockSource.TEACHER) return;
            throw new ApiException(HttpStatus.CONFLICT, "Student is locked by an administrator.");
        }

        student.setLocked(true);
        student.setLockSource(LockSource.TEACHER);
        student.setLockedAt(OffsetDateTime.now());
        students.save(student);
        refreshTokens.revokeAllActiveTokens(student);
        evictStudentCaches(student);
        if (student.getInvitationGeneration() != null) {
            invitationCancellations.cancelPending(student);
        }
    }

    @Transactional
    public void unlock(User currentTeacher, long studentId) {
        User student = requireOwnedStudentForUpdate(currentTeacher, studentId);
        if (!student.isLocked()) return;
        if (student.getLockSource() != LockSource.TEACHER) {
            throw new ApiException(HttpStatus.CONFLICT, "Student is locked by an administrator.");
        }

        student.setLocked(false);
        student.setLockSource(null);
        student.setLockedAt(null);
        students.save(student);
        evictStudentCaches(student);
    }

    public TeacherStudentInvitationResponse resend(User currentTeacher, long studentId) {
        return invitations.resend(currentTeacher, studentId);
    }

    public TeacherStudentResponse correctEmail(
            User currentTeacher, long studentId, UpdateTeacherStudentEmailRequest request) {
        return invitations.correctEmail(currentTeacher, studentId, request);
    }

    private User requireOwnedStudentForUpdate(User currentTeacher, long studentId) {
        return students.findOwnedStudentForUpdate(studentId, currentTeacher.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Student not found."));
    }

    /** Evicts every read model that can expose a student's lock state or course access. */
    private void evictStudentCaches(User student) {
        cacheInvalidation.evictAdminDashboard();
        cacheInvalidation.evictAccessForStudent(student.getId());
        cacheInvalidation.evictStudentLearning(student.getId());
    }

    private static String normalizeQuery(String q) {
        // Never pass a null LIKE operand: PostgreSQL cannot infer its type and fails the query.
        if (q == null) return "";
        String trimmed = q.trim();
        if (trimmed.length() > MAX_QUERY_LENGTH) trimmed = trimmed.substring(0, MAX_QUERY_LENGTH);
        return escapeLike(trimmed.toLowerCase(Locale.ROOT));
    }

    /** Escapes the LIKE wildcards and the escape character itself so search input stays literal. */
    private static String escapeLike(String value) {
        StringBuilder escaped = new StringBuilder(value.length());
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            if (character == '!' || character == '%' || character == '_') escaped.append('!');
            escaped.append(character);
        }
        return escaped.toString();
    }

    static TeacherStudentResponse toResponse(User student, TeacherStudentInvitationResponse invitation) {
        return new TeacherStudentResponse(student.getId(), student.getFullName(), student.getEmail(),
                student.isActive(), student.isLocked(), student.getLockSource(), student.isMustChangePassword(),
                student.getCreatedAt(), invitation);
    }
}
