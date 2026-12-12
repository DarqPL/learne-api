package com.learne.backend.monetization.dto;

import com.learne.backend.monetization.entity.Order;
import com.learne.backend.monetization.enums.OrderStatus;
import com.learne.backend.monetization.enums.OrderType;
import com.learne.backend.monetization.enums.PaymentProvider;
import com.learne.backend.monetization.service.PaymentInstruction;
import java.time.Instant;
import java.util.List;

public record OrderResponse(
        Long id,
        String publicId,
        OrderType orderType,
        OrderStatus status,
        Long originalAmountVnd,
        Long discountAmountVnd,
        Long finalAmountVnd,
        Long couponId,
        PaymentProvider paymentProvider,
        String paymentReference,
        boolean upgradeNow,
        Instant paidAt,
        Instant expiresAt,
        List<OrderItemResponse> items,
        PaymentInstructionResponse paymentInstructions
) {
    public static OrderResponse from(Order order) {
        return from(order, null);
    }

    public static OrderResponse from(Order order, PaymentInstruction paymentInstruction) {
        return new OrderResponse(
                order.getId(),
                order.getPublicId().toString(),
                order.getOrderType(),
                order.getStatus(),
                order.getOriginalAmountVnd(),
                order.getDiscountAmountVnd(),
                order.getFinalAmountVnd(),
                order.getCouponId(),
                order.getPaymentProvider(),
                order.getPaymentReference(),
                order.isUpgradeNow(),
                order.getPaidAt(),
                order.getExpiresAt(),
                order.getItems().stream().map(OrderItemResponse::from).toList(),
                PaymentInstructionResponse.from(paymentInstruction));
    }
}
