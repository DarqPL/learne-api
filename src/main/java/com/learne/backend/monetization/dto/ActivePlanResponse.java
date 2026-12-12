package com.learne.backend.monetization.dto;

import com.learne.backend.monetization.enums.PlanCode;
import java.time.Instant;

public record ActivePlanResponse(
        PlanCode planCode,
        Instant startsAt,
        Instant endsAt
) {
}
