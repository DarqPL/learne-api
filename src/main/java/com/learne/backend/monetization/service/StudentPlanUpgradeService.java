package com.learne.backend.monetization.service;

import com.learne.backend.cache.CacheInvalidationService;
import com.learne.backend.domain.auth.User;
import com.learne.backend.domain.auth.UserRepository;
import com.learne.backend.domain.auth.UserRole;
import com.learne.backend.monetization.dto.SubscriptionSummaryResponse;
import com.learne.backend.monetization.entity.Subscription;
import com.learne.backend.monetization.enums.PlanCode;
import com.learne.backend.monetization.enums.SubscriptionSource;
import com.learne.backend.monetization.enums.SubscriptionStatus;
import com.learne.backend.monetization.repository.SubscriptionRepository;
import com.learne.backend.shared.api.ApiException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StudentPlanUpgradeService {
    private static final String UPGRADE_CANCEL_REASON = "Upgraded to PRO immediately.";

    private final UserRepository userRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final PlanTimelineService planTimelineService;
    private final StudentSubscriptionSummaryService subscriptionSummaryService;
    private final CacheInvalidationService cacheInvalidationService;
    private final Clock clock;

    public StudentPlanUpgradeService(UserRepository userRepository,
                                     SubscriptionRepository subscriptionRepository,
                                     PlanTimelineService planTimelineService,
                                     StudentSubscriptionSummaryService subscriptionSummaryService,
                                     CacheInvalidationService cacheInvalidationService,
                                     Clock clock) {
        this.userRepository = userRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.planTimelineService = planTimelineService;
        this.subscriptionSummaryService = subscriptionSummaryService;
        this.cacheInvalidationService = cacheInvalidationService;
        this.clock = clock;
    }

    @Transactional
    public SubscriptionSummaryResponse upgradeNow(User student, Long subscriptionId) {
        User lockedStudent = userRepository.findByIdForUpdate(student.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Student not found."));
        if (lockedStudent.getRole() != UserRole.STUDENT) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Student not found.");
        }

        Subscription target = subscriptionRepository.findByIdAndUserForUpdate(subscriptionId, lockedStudent)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Subscription not found."));

        Instant now = Instant.now(clock);
        requireQueuedPurchasedPro(target, now);

        List<Subscription> timeline = planTimelineService.activeAndUpcoming(lockedStudent, now);
        Subscription activeVip = requireUpgradeableVip(timeline, target, now);
        Subscription lockedVip = subscriptionRepository.findByIdForUpdate(activeVip.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT,
                        "Only a single active purchased VIP subscription can be upgraded."));

        activateQueuedPro(target, lockedStudent, now);
        cancelActiveVip(lockedVip, lockedStudent, now);

        cacheInvalidationService.evictAccessForStudent(lockedStudent.getId());
        cacheInvalidationService.evictStudentLearning(lockedStudent.getId());
        cacheInvalidationService.evictAdminDashboard();

        return subscriptionSummaryService.summary(lockedStudent);
    }

    private void requireQueuedPurchasedPro(Subscription target, Instant now) {
        if (target.getPlanCode() != PlanCode.PRO
                || target.getSource() != SubscriptionSource.PURCHASE) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Only a purchased PRO subscription can be activated early.");
        }
        if (target.getStatus() != SubscriptionStatus.ACTIVE
                || !target.getStartsAt().isAfter(now)
                || !target.getEndsAt().isAfter(now)) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Only an upcoming PRO subscription can be activated early.");
        }
    }

    private Subscription requireUpgradeableVip(List<Subscription> timeline, Subscription target, Instant now) {
        List<Subscription> upcoming = planTimelineService.upcoming(timeline, now);
        if (upcoming.size() != 1 || !upcoming.get(0).getId().equals(target.getId())) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Only one upcoming PRO subscription can be activated early.");
        }

        List<Subscription> active = planTimelineService.active(timeline, now);
        if (active.size() != 1) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Only a single active purchased VIP subscription can be upgraded.");
        }
        Subscription activeVip = active.get(0);
        if (activeVip.getPlanCode() != PlanCode.VIP
                || activeVip.getSource() != SubscriptionSource.PURCHASE) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Only a single active purchased VIP subscription can be upgraded.");
        }
        return activeVip;
    }

    private void activateQueuedPro(Subscription target, User student, Instant now) {
        Duration duration = Duration.between(target.getStartsAt(), target.getEndsAt());
        target.setOriginalStartsAt(target.getStartsAt());
        target.setOriginalEndsAt(target.getEndsAt());
        target.setStartsAt(now);
        target.setEndsAt(now.plus(duration));
        target.setActivatedEarlyAt(now);
        target.setActivatedEarlyBy(student);
        subscriptionRepository.save(target);
    }

    private void cancelActiveVip(Subscription vip, User student, Instant now) {
        vip.setStatus(SubscriptionStatus.CANCELLED);
        vip.setCancelledBy(student);
        vip.setCancelledAt(now);
        vip.setCancelReason(UPGRADE_CANCEL_REASON);
        subscriptionRepository.save(vip);
    }
}
