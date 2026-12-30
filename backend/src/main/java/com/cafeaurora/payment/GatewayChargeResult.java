package com.cafeaurora.payment;

import java.util.Map;

public record GatewayChargeResult(
        String externalId,
        String qrCode,
        String checkoutUrl,
        Map<String, Object> metadata
) {
}
