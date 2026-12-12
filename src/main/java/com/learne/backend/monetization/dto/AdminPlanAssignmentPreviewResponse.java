package com.learne.backend.monetization.dto;

import com.learne.backend.monetization.enums.PlanCode;
import java.time.Instant;
import java.util.List;

public record AdminPlanAssignmentPreviewResponse(
        String timelineToken,
        PlanCode planCode,
        Instant startsAt,
        Instant endsAt,
        PlanCode currentPlanCode,
        Instant currentPlanEndsAt,
        List<AdminUpcomingPlanResponse> upcomingPlans,
        long pendingSamePlanOrderCount
) {
}
