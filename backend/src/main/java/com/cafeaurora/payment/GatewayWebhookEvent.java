package com.cafeaurora.payment;

import com.cafeaurora.domain.enums.PaymentStatus;

import java.util.Map;

public record GatewayWebhookEvent(
        String eventId,
        String externalId,
        PaymentStatus status,
        Map<String, Object> payload
) {
}
