package com.learne.backend.monetization.dto;

import com.learne.backend.monetization.enums.PlanCode;
import com.learne.backend.monetization.enums.SubscriptionSource;
import java.time.Instant;

public record AdminStudentSubscriptionResponse(
        Long id,
        PlanCode planCode,
        SubscriptionSource source,
        String state,
        Instant startsAt,
        Instant endsAt,
        String orderPublicId,
        String grantedByName,
        String grantReason,
        String cancelledByName,
        Instant cancelledAt,
        String cancelReason,
        Instant originalStartsAt,
        Instant originalEndsAt,
        Instant activatedEarlyAt,
        String activatedEarlyByName
) {
}
