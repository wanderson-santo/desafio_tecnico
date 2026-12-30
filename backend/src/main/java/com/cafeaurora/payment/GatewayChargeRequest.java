package com.cafeaurora.payment;

import java.math.BigDecimal;
import java.util.UUID;

public record GatewayChargeRequest(
        UUID orderId,
        BigDecimal amount,
        String customerName,
        String customerEmail,
        String description
) {
}
