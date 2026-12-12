package com.learne.backend.monetization.dto;

import com.learne.backend.monetization.enums.PlanCode;
import java.time.Instant;

public record UpcomingPlanResponse(
        PlanCode planCode,
        Instant startsAt,
        Instant endsAt
) {
}
