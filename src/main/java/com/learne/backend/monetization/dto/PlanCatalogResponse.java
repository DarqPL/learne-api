package com.learne.backend.monetization.dto;

import com.learne.backend.monetization.enums.PlanCode;
import java.time.Instant;

public record PlanCatalogResponse(
        PlanCode planCode,
        String name,
        Long priceVnd,
        Instant updatedAt,
        String updatedByName) {
}
