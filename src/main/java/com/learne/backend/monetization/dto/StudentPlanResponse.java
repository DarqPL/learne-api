package com.learne.backend.monetization.dto;

import com.learne.backend.monetization.enums.PlanCode;

public record StudentPlanResponse(
        PlanCode planCode,
        String name,
        Long priceVnd) {
}
