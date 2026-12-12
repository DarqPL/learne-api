package com.learne.backend.monetization.dto;

public record UpdatePlanPriceRequest(
        Long priceVnd,
        String reason) {
}
