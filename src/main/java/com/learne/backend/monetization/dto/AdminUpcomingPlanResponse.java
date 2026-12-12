package com.learne.backend.monetization.dto;

import com.learne.backend.monetization.enums.PlanCode;
import java.time.Instant;

public record AdminUpcomingPlanResponse(
        PlanCode planCode,
        Instant startsAt,
        Instant endsAt
) {
}
