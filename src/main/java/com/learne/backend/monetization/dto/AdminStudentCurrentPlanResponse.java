package com.learne.backend.monetization.dto;

import com.learne.backend.monetization.enums.PlanCode;
import com.learne.backend.monetization.enums.SubscriptionSource;
import java.time.Instant;

public record AdminStudentCurrentPlanResponse(
        PlanCode planCode,
        Instant startsAt,
        Instant endsAt,
        SubscriptionSource source
) {
}
