package com.learne.backend.monetization.dto;

import com.learne.backend.monetization.enums.PlanCode;
import java.time.Instant;

public record PlanPriceHistoryResponse(
        Long id,
        PlanCode planCode,
        Long oldPriceVnd,
        Long newPriceVnd,
        String reason,
        String changedByName,
        Instant changedAt) {
}
