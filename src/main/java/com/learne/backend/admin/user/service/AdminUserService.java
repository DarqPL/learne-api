package com.learne.backend.admin.user.service;

import com.learne.backend.admin.user.dto.AdminStudentAiConversationResponse;
import com.learne.backend.admin.user.dto.AdminStudentDetailResponse;
import com.learne.backend.admin.user.dto.AdminStudentEnrollmentResponse;
import com.learne.backend.admin.user.dto.AdminStudentGrammarCheckResponse;
import com.learne.backend.admin.user.dto.AdminStudentQuizAttemptResponse;
import com.learne.backend.admin.user.dto.AdminStudentSummaryResponse;
import com.learne.backend.admin.user.dto.AdminStudentSummaryRow;
import com.learne.backend.admin.user.dto.AdminTeacherResponse;
import com.learne.backend.admin.user.dto.CreateTeacherRequest;
import com.learne.backend.ai.grammar.repository.GrammarCheckRepository;
import com.learne.backend.ai.tutor.repository.AiConversationRepository;
import com.learne.backend.auth.session.service.RefreshTokenService;
import com.learne.backend.cache.CacheInvalidationService;
import com.learne.backend.domain.auth.AccountOrigin;
import com.learne.backend.domain.auth.LockSource;
import com.learne.backend.domain.auth.User;
import com.learne.backend.domain.auth.UserRepository;
import com.learne.backend.domain.auth.UserRole;
import com.learne.backend.monetization.dto.AdminStudentPlanHistoryResponse;
import com.learne.backend.monetization.entity.Subscription;
import com.learne.backend.monetization.repository.SubscriptionRepository;
import com.learne.backend.monetization.service.AdminSubscriptionService;
import com.learne.backend.monetization.service.PlanTimelineService;
import com.learne.backend.shared.api.ApiException;
import com.learne.backend.shared.pagination.NumberedPageResponse;
import com.learne.backend.student.learning.dto.StudentStatsResponse;
import com.learne.backend.student.learning.enums.LessonProgressStatus;
import com.learne.backend.student.learning.repository.CourseEnrollmentRepository;
import com.learne.backend.student.learning.repository.QuizAttemptRepository;
import com.learne.backend.student.learning.repository.UserStatsRepository;
import com.learne.backend.teacher.profile.repository.TeacherProfileRepository;
import com.learne.backend.teacher.student.service.StudentInvitationCancellationService;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminUserService {

    private final UserRepository userRepository;
    private final TeacherProfileRepository teacherProfileRepository;
    private final RefreshTokenService refreshTokenService;
    private final PasswordEncoder passwordEncoder;
    private final TemporaryPasswordGenerator temporaryPasswordGenerator;
    private final TeacherInvitationMailService teacherInvitationMailService;
    private final UserStatsRepository userStatsRepository;
    private final CourseEnrollmentRepository courseEnrollmentRepository;
    private final QuizAttemptRepository quizAttemptRepository;
    private final GrammarCheckRepository grammarCheckRepository;
    private final AiConversationRepository aiConversationRepository;
    private final CacheInvalidationService cacheInvalidationService;
    private final TeacherInvitationService invitations;
    private final StudentInvitationCancellationService invitationCancellations;
    private final SubscriptionRepository subscriptionRepository;
    private final PlanTimelineService planTimelineService;
    private final AdminSubscriptionService adminSubscriptionService;
    private final Clock clock;

    public AdminUserService(
            UserRepository userRepository,
            TeacherProfileRepository teacherProfileRepository,
            RefreshTokenService refreshTokenService,
            PasswordEncoder passwordEncoder,
            TemporaryPasswordGenerator temporaryPasswordGenerator,
            TeacherInvitationMailService teacherInvitationMailService,
            UserStatsRepository userStatsRepository,
            CourseEnrollmentRepository courseEnrollmentRepository,
            QuizAttemptRepository quizAttemptRepository,
            GrammarCheckRepository grammarCheckRepository,
            AiConversationRepository aiConversationRepository,
            CacheInvalidationService cacheInvalidationService, TeacherInvitationService invitations,
            StudentInvitationCancellationService invitationCancellations,
            SubscriptionRepository subscriptionRepository,
            PlanTimelineService planTimelineService,
            AdminSubscriptionService adminSubscriptionService,
            Clock clock) {
        this.invitations = invitations;
        this.invitationCancellations = invitationCancellations;
        this.userRepository = userRepository;
        this.teacherProfileRepository = teacherProfileRepository;
        this.refreshTokenService = refreshTokenService;
        this.passwordEncoder = passwordEncoder;
        this.temporaryPasswordGenerator = temporaryPasswordGenerator;
        this.teacherInvitationMailService = teacherInvitationMailService;
        this.userStatsRepository = userStatsRepository;
        this.courseEnrollmentRepository = courseEnrollmentRepository;
        this.quizAttemptRepository = quizAttemptRepository;
        this.grammarCheckRepository = grammarCheckRepository;
        this.aiConversationRepository = aiConversationRepository;
        this.cacheInvalidationService = cacheInvalidationService;
        this.subscriptionRepository = subscriptionRepository;
        this.planTimelineService = planTimelineService;
        this.adminSubscriptionService = adminSubscriptionService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public NumberedPageResponse<AdminTeacherResponse> listTeachers(int page, int size) {
        var result = userRepository.findByRole(UserRole.TEACHER,
                PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "createdAt").and(Sort.by("id"))));
        var deliveries = invitations.deliveryByTeacherIds(result.getContent().stream().map(User::getId).toList());
        List<AdminTeacherResponse> content = result.getContent().stream()
                .map(user -> AdminTeacherResponse.from(user, teacherProfileRepository.findByUser(user).orElse(null), deliveries.get(user.getId())))
                .toList();
        return new NumberedPageResponse<>(content, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public NumberedPageResponse<AdminStudentSummaryResponse> listStudents(int page, int size) {
        var result = userRepository.findStudentSummaries(
                UserRole.STUDENT, LessonProgressStatus.COMPLETED, PageRequest.of(page, size));
        List<AdminStudentSummaryRow> rows = result.getContent();
        Instant now = Instant.now(clock);
        Map<Long, List<Subscription>> subscriptionsByUser = rows.isEmpty()
                ? Map.of()
                : subscriptionRepository.findActiveOrUpcomingByUserIdIn(
                                rows.stream().map(AdminStudentSummaryRow::userId).toList(), now)
                        .stream()
                        .collect(Collectors.groupingBy(subscription -> subscription.getUser().getId()));
        List<AdminStudentSummaryResponse> content = rows.stream()
                .map(row -> toSummaryResponse(row, subscriptionsByUser.getOrDefault(row.userId(), List.of()), now))
                .toList();
        return new NumberedPageResponse<>(content, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    private AdminStudentSummaryResponse toSummaryResponse(AdminStudentSummaryRow row,
                                                          List<Subscription> subscriptions,
                                                          Instant now) {
        Subscription currentPlan = planTimelineService.currentPlan(subscriptions, now).orElse(null);
        Subscription nextPlan = planTimelineService.nextPlan(subscriptions, now).orElse(null);
        return new AdminStudentSummaryResponse(
                row.userId(),
                row.fullName(),
                row.email(),
                row.locked(),
                row.mustChangePassword(),
                row.totalXp(),
                row.currentStreakDays(),
                row.longestStreakDays(),
                row.lastActivityDate(),
                row.enrollmentCount(),
                row.completedLessonCount(),
                currentPlan == null ? null : currentPlan.getPlanCode(),
                currentPlan == null ? null : currentPlan.getEndsAt(),
                nextPlan == null ? null : nextPlan.getPlanCode(),
                nextPlan == null ? null : nextPlan.getStartsAt());
    }

    @Transactional(readOnly = true)
    public AdminStudentDetailResponse getStudent(Long userId) {
        User student = userRepository.findByIdAndRole(userId, UserRole.STUDENT)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Student not found."));
        StudentStatsResponse stats = userStatsRepository.findByUser(student)
                .map(StudentStatsResponse::from)
                .orElseGet(this::emptyStats);
        PageRequest recentLimit = PageRequest.of(0, 5);
        AdminStudentPlanHistoryResponse planHistory = adminSubscriptionService.history(userId);

        return new AdminStudentDetailResponse(
                student.getId(),
                student.getFullName(),
                student.getEmail(),
                student.isLocked(),
                student.isMustChangePassword(),
                stats,
                courseEnrollmentRepository.findByUserWithDetailsOrderByEnrolledAtDescIdDesc(student).stream()
                        .limit(5)
                        .map(enrollment -> new AdminStudentEnrollmentResponse(
                                enrollment.getId(),
                                enrollment.getCourse().getId(),
                                enrollment.getCourse().getName(),
                                enrollment.getStatus(),
                                enrollment.getProgressPercent(),
                                enrollment.getEnrolledAt()))
                        .toList(),
                quizAttemptRepository.findRecentByUser(student, recentLimit).stream()
                        .map(attempt -> new AdminStudentQuizAttemptResponse(
                                attempt.getId(),
                                attempt.getLesson().getTitle(),
                                attempt.getScorePercent(),
                                attempt.isPassed(),
                                attempt.getSubmittedAt()))
                        .toList(),
                grammarCheckRepository.findRecentByUser(student, recentLimit).stream()
                        .map(grammarCheck -> new AdminStudentGrammarCheckResponse(
                                grammarCheck.getId(),
                                grammarCheck.getInputText(),
                                null,
                                grammarCheck.getCreatedAt()))
                        .toList(),
                aiConversationRepository.findByUserOrderByLastMessageAtDescIdDesc(student, recentLimit).stream()
                        .map(conversation -> new AdminStudentAiConversationResponse(
                                conversation.getId(),
                                conversation.getTitle(),
                                conversation.getPracticeType(),
                                conversation.getUpdatedAt()))
                        .toList(),
                student.getAccountOrigin() == AccountOrigin.TEACHER_CREATED,
                planHistory.currentPlan(),
                planHistory.nextPlan(),
                planHistory.subscriptions());
    }

    @Transactional
    public void lockUser(Long userId, User currentAdmin) {
        if (currentAdmin.getId().equals(userId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Admin cannot lock their own account.");
        }
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found."));
        user.setLocked(true);
        user.setLockedAt(OffsetDateTime.now());
        user.setLockSource(LockSource.ADMIN);
        userRepository.save(user);
        refreshTokenService.revokeAllActiveTokens(user);
        if (user.getRole() == UserRole.STUDENT && user.getInvitationGeneration() != null) {
            invitationCancellations.cancelPending(user);
        }
        evictLockCaches(user);
    }

    @Transactional
    public void unlockUser(Long userId) {
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found."));
        user.setLocked(false);
        user.setLockedAt(null);
        user.setLockSource(null);
        userRepository.save(user);
        evictLockCaches(user);
    }

    private void evictLockCaches(User user) {
        cacheInvalidationService.evictAdminDashboard();
        if (user.getRole() == UserRole.STUDENT) {
            cacheInvalidationService.evictAccessForStudent(user.getId());
            cacheInvalidationService.evictStudentLearning(user.getId());
        }
    }

    @Transactional
    public User createTeacher(CreateTeacherRequest request) {
        String email = normalizeEmail(request.email());
        if (userRepository.findByEmail(email).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "Email is already registered.");
        }

        String temporaryPassword = temporaryPasswordGenerator.generate();
        User teacher = new User();
        teacher.setEmail(email);
        teacher.setFullName(request.fullName().trim());
        teacher.setPasswordHash(passwordEncoder.encode(temporaryPassword));
        teacher.setRole(UserRole.TEACHER);
        teacher.setActive(true);
        teacher.setLocked(false);
        teacher.setMustChangePassword(true);
        teacher.setAccountOrigin(AccountOrigin.ADMIN_CREATED);
        teacher.setInvitationGeneration(java.util.UUID.randomUUID());
        java.time.Instant generatedAt = java.time.Instant.now();

        User savedTeacher = userRepository.save(teacher);
        teacherInvitationMailService.sendTeacherInvitation(savedTeacher, temporaryPassword,
                savedTeacher.getInvitationGeneration(), generatedAt.plus(java.time.Duration.ofHours(24)));
        cacheInvalidationService.evictAdminDashboard();
        return savedTeacher;
    }

    private String normalizeEmail(String email) {
        return email.toLowerCase().trim();
    }

    private StudentStatsResponse emptyStats() {
        return new StudentStatsResponse(0, 0, 0, null);
    }
}
