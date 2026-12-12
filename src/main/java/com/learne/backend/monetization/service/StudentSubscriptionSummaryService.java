package com.learne.backend.monetization.service;

import com.learne.backend.domain.auth.AccountOrigin;
import com.learne.backend.domain.auth.User;
import com.learne.backend.monetization.dto.ActivePlanResponse;
import com.learne.backend.monetization.dto.AiQuotaSnapshot;
import com.learne.backend.monetization.dto.EarlyUpgradeOfferResponse;
import com.learne.backend.monetization.dto.SubscriptionSummaryResponse;
import com.learne.backend.monetization.dto.UpcomingPlanResponse;
import com.learne.backend.monetization.entity.Subscription;
import com.learne.backend.monetization.enums.PlanCode;
import com.learne.backend.monetization.enums.SubscriptionSource;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StudentSubscriptionSummaryService {
    private final PlanTimelineService planTimelineService;
    private final AiUsageGuard aiUsageGuard;
    private final Clock clock;

    public StudentSubscriptionSummaryService(PlanTimelineService planTimelineService,
                                             AiUsageGuard aiUsageGuard,
                                             Clock clock) {
        this.planTimelineService = planTimelineService;
        this.aiUsageGuard = aiUsageGuard;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public SubscriptionSummaryResponse summary(User student) {
        Instant now = Instant.now(clock);
        List<Subscription> timeline = planTimelineService.activeAndUpcoming(student, now);
        List<Subscription> active = planTimelineService.active(timeline, now);
        List<Subscription> upcoming = planTimelineService.upcoming(timeline, now);
        Subscription highestRanked = planTimelineService.currentPlan(timeline, now).orElse(null);
        AiQuotaSnapshot quotaSnapshot = aiUsageGuard.snapshot(student);

        List<ActivePlanResponse> activePlans = active.stream()
                .map(row -> new ActivePlanResponse(row.getPlanCode(), row.getStartsAt(), row.getEndsAt()))
                .toList();
        List<UpcomingPlanResponse> upcomingPlans = upcoming.stream()
                .sorted(Comparator.comparing(Subscription::getStartsAt).thenComparing(Subscription::getId))
                .map(row -> new UpcomingPlanResponse(row.getPlanCode(), row.getStartsAt(), row.getEndsAt()))
                .toList();

        Optional<Subscription> activeVip = planTimelineService.singleActivePurchasedVip(timeline, now);
        boolean canUpgradeVipToProOnCheckout = activeVip.isPresent() && upcoming.isEmpty();
        EarlyUpgradeOfferResponse upgradeOffer = earlyUpgradeOffer(activeVip.orElse(null), upcoming, now);

        return new SubscriptionSummaryResponse(
                highestRanked == null ? null : highestRanked.getPlanCode(),
                quotaSnapshot.dailyLimit(),
                quotaSnapshot.usedToday(),
                highestRanked == null ? null : highestRanked.getStartsAt(),
                highestRanked == null ? null : highestRanked.getEndsAt(),
                student.getAccountOrigin() == AccountOrigin.TEACHER_CREATED,
                activePlans,
                upcomingPlans,
                planTimelineService.timelineEnd(timeline, now),
                canUpgradeVipToProOnCheckout,
                upgradeOffer);
    }

    private EarlyUpgradeOfferResponse earlyUpgradeOffer(Subscription activeVip,
                                                        List<Subscription> upcoming,
                                                        Instant now) {
        if (activeVip == null || upcoming.size() != 1) {
            return null;
        }
        Subscription target = upcoming.get(0);
        if (target.getPlanCode() != PlanCode.PRO
                || target.getSource() != SubscriptionSource.PURCHASE) {
            return null;
        }
        long durationSeconds = Duration.between(target.getStartsAt(), target.getEndsAt()).getSeconds();
        return new EarlyUpgradeOfferResponse(
                target.getId(),
                target.getPlanCode(),
                target.getStartsAt(),
                target.getEndsAt(),
                activeVip.getEndsAt(),
                now,
                now.plusSeconds(durationSeconds));
    }
}
