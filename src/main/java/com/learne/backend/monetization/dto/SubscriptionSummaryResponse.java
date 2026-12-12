package com.learne.backend.monetization.dto;

import com.learne.backend.monetization.enums.PlanCode;
import java.time.Instant;
import java.util.List;

public record SubscriptionSummaryResponse(
        PlanCode planCode,
        int aiDailyLimit,
        int aiUsedToday,
        Instant startsAt,
        Instant endsAt,
        boolean proPlusEligible,
        List<ActivePlanResponse> activePlans,
        List<UpcomingPlanResponse> upcomingPlans,
        Instant timelineEnd,
        boolean canUpgradeVipToProOnCheckout,
        EarlyUpgradeOfferResponse upgradeOffer
) {
}
