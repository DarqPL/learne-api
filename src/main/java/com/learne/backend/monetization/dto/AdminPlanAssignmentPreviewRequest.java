package com.learne.backend.monetization.dto;

import com.learne.backend.monetization.enums.PlanCode;

public record AdminPlanAssignmentPreviewRequest(
        PlanCode planCode,
        Integer durationDays
) {
}
