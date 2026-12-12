package com.learne.backend.monetization.dto;

import java.util.List;

public record AdminStudentPlanHistoryResponse(
        AdminStudentCurrentPlanResponse currentPlan,
        AdminUpcomingPlanResponse nextPlan,
        List<AdminStudentSubscriptionResponse> subscriptions
) {
}
