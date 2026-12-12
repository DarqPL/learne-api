package com.learne.backend.monetization.service;

import com.learne.backend.cache.CacheInvalidationService;
import com.learne.backend.domain.auth.AccountOrigin;
import com.learne.backend.domain.auth.User;
import com.learne.backend.domain.auth.UserRepository;
import com.learne.backend.domain.auth.UserRole;
import com.learne.backend.monetization.dto.AdminPlanAssignmentPreviewRequest;
import com.learne.backend.monetization.dto.AdminPlanAssignmentPreviewResponse;
import com.learne.backend.monetization.dto.AdminPlanAssignmentRequest;
import com.learne.backend.monetization.dto.AdminStudentCurrentPlanResponse;
import com.learne.backend.monetization.dto.AdminStudentPlanHistoryResponse;
import com.learne.backend.monetization.dto.AdminStudentSubscriptionResponse;
import com.learne.backend.monetization.dto.AdminUpcomingPlanResponse;
import com.learne.backend.monetization.entity.Order;
import com.learne.backend.monetization.entity.Subscription;
import com.learne.backend.monetization.enums.PlanCode;
import com.learne.backend.monetization.enums.SubscriptionSource;
import com.learne.backend.monetization.enums.SubscriptionStatus;
import com.learne.backend.monetization.repository.OrderRepository;
import com.learne.backend.monetization.repository.SubscriptionRepository;
import com.learne.backend.shared.api.ApiException;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminSubscriptionService {
    private static final int DEFAULT_DURATION_DAYS = 30;
    private static final int MIN_DURATION_DAYS = 1;
    private static final int MAX_DURATION_DAYS = 365;
    private static final int MIN_REASON_LENGTH = 3;
    private static final int MAX_REASON_LENGTH = 500;

    private final UserRepository userRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final OrderRepository orderRepository;
    private final PlanTimelineService planTimelineService;
    private final VipSelectionService vipSelectionService;
    private final CacheInvalidationService cacheInvalidationService;
    private final Clock clock;

    public AdminSubscriptionService(UserRepository userRepository,
                                    SubscriptionRepository subscriptionRepository,
                                    OrderRepository orderRepository,
                                    PlanTimelineService planTimelineService,
                                    VipSelectionService vipSelectionService,
                                    CacheInvalidationService cacheInvalidationService,
                                    Clock clock) {
        this.userRepository = userRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.orderRepository = orderRepository;
        this.planTimelineService = planTimelineService;
        this.vipSelectionService = vipSelectionService;
        this.cacheInvalidationService = cacheInvalidationService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public AdminPlanAssignmentPreviewResponse preview(Long userId, AdminPlanAssignmentPreviewRequest request) {
        User student = requireStudent(userId);
        PlanCode planCode = requirePlanCode(request.planCode());
        int durationDays = normalizeDuration(request.durationDays());
        requireProPlusEligibility(student, planCode);

        Instant now = Instant.now(clock);
        List<Subscription> rows = planTimelineService.activeAndUpcoming(student, now);
        Instant startsAt = assignmentStart(rows, now);
        Instant endsAt = startsAt.plus(durationDays, ChronoUnit.DAYS);

        Subscription currentPlan = planTimelineService.currentPlan(rows, now).orElse(null);
        List<AdminUpcomingPlanResponse> upcomingPlans = planTimelineService.upcoming(rows, now).stream()
                .map(row -> new AdminUpcomingPlanResponse(
                        row.getPlanCode(),
                        row.getStartsAt(),
                        row.getEndsAt()))
                .toList();

        return new AdminPlanAssignmentPreviewResponse(
                planTimelineService.timelineToken(rows),
                planCode,
                startsAt,
                endsAt,
                currentPlan == null ? null : currentPlan.getPlanCode(),
                currentPlan == null ? null : currentPlan.getEndsAt(),
                upcomingPlans,
                orderRepository.countPendingPlanOrders(student, planCode, now));
    }

    @Transactional
    public AdminStudentPlanHistoryResponse assign(Long userId,
                                                  AdminPlanAssignmentRequest request,
                                                  User admin) {
        User student = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Student not found."));
        requireStudentRole(student);
        PlanCode planCode = requirePlanCode(request.planCode());
        int durationDays = normalizeDuration(request.durationDays());
        String reason = normalizeReason(request.reason());
        requireProPlusEligibility(student, planCode);

        Instant now = Instant.now(clock);
        List<Subscription> rows = planTimelineService.activeAndUpcoming(student, now);
        String currentToken = planTimelineService.timelineToken(rows);
        if (request.timelineToken() == null || !currentToken.equals(request.timelineToken())) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Plan timeline changed. Review the new schedule.");
        }

        Instant startsAt = assignmentStart(rows, now);
        Subscription subscription = new Subscription();
        subscription.setUser(student);
        subscription.setPlanCode(planCode);
        subscription.setStatus(SubscriptionStatus.ACTIVE);
        subscription.setSource(SubscriptionSource.ADMIN_GRANT);
        subscription.setStartsAt(startsAt);
        subscription.setEndsAt(startsAt.plus(durationDays, ChronoUnit.DAYS));
        subscription.setGrantedBy(admin);
        subscription.setGrantReason(reason);
        Subscription saved = subscriptionRepository.save(subscription);

        if (planCode == PlanCode.VIP) {
            vipSelectionService.initializeSelectionsForNewWindow(student, saved);
        }

        cacheInvalidationService.evictAccessForStudent(student.getId());
        cacheInvalidationService.evictStudentLearning(student.getId());
        cacheInvalidationService.evictAdminDashboard();

        return history(userId);
    }

    @Transactional
    public AdminStudentPlanHistoryResponse cancel(Long userId,
                                                  Long subscriptionId,
                                                  String reason,
                                                  User admin) {
        User student = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Student not found."));
        requireStudentRole(student);

        Subscription subscription = subscriptionRepository.findByIdAndUserForUpdate(subscriptionId, student)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Subscription not found."));
        if (subscription.getSource() != SubscriptionSource.ADMIN_GRANT) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Purchased plan subscriptions cannot be cancelled from Admin.");
        }

        Instant now = Instant.now(clock);
        if (subscription.getStatus() != SubscriptionStatus.ACTIVE
                || !subscription.getEndsAt().isAfter(now)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Only active Admin-granted subscriptions can be cancelled.");
        }

        subscription.setStatus(SubscriptionStatus.CANCELLED);
        subscription.setCancelledBy(admin);
        subscription.setCancelledAt(now);
        subscription.setCancelReason(normalizeReason(reason));
        subscriptionRepository.save(subscription);

        cacheInvalidationService.evictAccessForStudent(student.getId());
        cacheInvalidationService.evictStudentLearning(student.getId());
        cacheInvalidationService.evictAdminDashboard();

        return history(userId);
    }

    @Transactional(readOnly = true)
    public AdminStudentPlanHistoryResponse history(Long userId) {
        User student = requireStudent(userId);
        Instant now = Instant.now(clock);
        List<Subscription> subscriptions = subscriptionRepository
                .findByUserOrderByStartsAtDescIdDesc(student);

        AdminStudentCurrentPlanResponse currentPlan = planTimelineService.currentPlan(subscriptions, now)
                .map(row -> new AdminStudentCurrentPlanResponse(
                        row.getPlanCode(),
                        row.getStartsAt(),
                        row.getEndsAt(),
                        row.getSource()))
                .orElse(null);
        AdminUpcomingPlanResponse nextPlan = planTimelineService.nextPlan(subscriptions, now)
                .map(row -> new AdminUpcomingPlanResponse(
                        row.getPlanCode(),
                        row.getStartsAt(),
                        row.getEndsAt()))
                .orElse(null);

        List<AdminStudentSubscriptionResponse> rows = subscriptions.stream()
                .map(row -> toResponse(row, now))
                .toList();
        return new AdminStudentPlanHistoryResponse(currentPlan, nextPlan, rows);
    }

    private AdminStudentSubscriptionResponse toResponse(Subscription subscription, Instant now) {
        Order order = subscription.getOrder();
        return new AdminStudentSubscriptionResponse(
                subscription.getId(),
                subscription.getPlanCode(),
                subscription.getSource(),
                displayState(subscription, now),
                subscription.getStartsAt(),
                subscription.getEndsAt(),
                order == null ? null : order.getPublicId().toString(),
                subscription.getGrantedBy() == null ? null : subscription.getGrantedBy().getFullName(),
                subscription.getGrantReason(),
                subscription.getCancelledBy() == null ? null : subscription.getCancelledBy().getFullName(),
                subscription.getCancelledAt(),
                subscription.getCancelReason(),
                subscription.getOriginalStartsAt(),
                subscription.getOriginalEndsAt(),
                subscription.getActivatedEarlyAt(),
                subscription.getActivatedEarlyBy() == null
                        ? null
                        : subscription.getActivatedEarlyBy().getFullName());
    }

    private String displayState(Subscription subscription, Instant now) {
        if (subscription.getStatus() == SubscriptionStatus.CANCELLED) {
            return "CANCELLED";
        }
        if (!subscription.getEndsAt().isAfter(now)) {
            return "EXPIRED";
        }
        if (subscription.getStartsAt().isAfter(now)) {
            return "UPCOMING";
        }
        return "ACTIVE";
    }

    private User requireStudent(Long userId) {
        return userRepository.findByIdAndRole(userId, UserRole.STUDENT)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Student not found."));
    }

    private void requireStudentRole(User user) {
        if (user.getRole() != UserRole.STUDENT) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Student not found.");
        }
    }

    private PlanCode requirePlanCode(PlanCode planCode) {
        if (planCode == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "planCode is required.");
        }
        return planCode;
    }

    private int normalizeDuration(Integer durationDays) {
        int normalized = durationDays == null ? DEFAULT_DURATION_DAYS : durationDays;
        if (normalized < MIN_DURATION_DAYS || normalized > MAX_DURATION_DAYS) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Duration must be between " + MIN_DURATION_DAYS + " and " + MAX_DURATION_DAYS + " days.");
        }
        return normalized;
    }

    private String normalizeReason(String reason) {
        String normalized = reason == null ? "" : reason.trim();
        if (normalized.length() < MIN_REASON_LENGTH || normalized.length() > MAX_REASON_LENGTH) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Reason must be between " + MIN_REASON_LENGTH + " and " + MAX_REASON_LENGTH + " characters.");
        }
        return normalized;
    }

    private void requireProPlusEligibility(User student, PlanCode planCode) {
        if (planCode == PlanCode.PRO_PLUS && student.getAccountOrigin() != AccountOrigin.TEACHER_CREATED) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "PRO_PLUS is only available for teacher-created students.");
        }
    }

    private Instant assignmentStart(List<Subscription> rows, Instant now) {
        Instant timelineEnd = planTimelineService.timelineEnd(rows, now);
        return timelineEnd == null ? now : timelineEnd;
    }
}
