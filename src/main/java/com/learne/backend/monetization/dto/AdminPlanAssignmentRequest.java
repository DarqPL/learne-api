package com.learne.backend.monetization.dto;

import com.learne.backend.monetization.enums.PlanCode;

public record AdminPlanAssignmentRequest(
        PlanCode planCode,
        Integer durationDays,
        String reason,
        String timelineToken
) {
}
