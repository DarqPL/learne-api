package com.learne.backend.monetization.dto;

public record CheckoutPlanRequest(String couponCode, Boolean upgradeNow) {
}
