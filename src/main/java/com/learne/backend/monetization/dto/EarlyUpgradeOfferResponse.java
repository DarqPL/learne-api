package com.learne.backend.monetization.dto;

import com.learne.backend.monetization.enums.PlanCode;
import java.time.Instant;

public record EarlyUpgradeOfferResponse(
        Long subscriptionId,
        PlanCode targetPlanCode,
        Instant targetStartsAt,
        Instant targetEndsAt,
        Instant currentPlanEndsAt,
        Instant newStartsAt,
        Instant newEndsAt
) {
}
