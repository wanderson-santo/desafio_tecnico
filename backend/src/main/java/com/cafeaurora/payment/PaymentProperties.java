package com.cafeaurora.payment;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.payment")
public record PaymentProperties(
        String gateway,
        String webhookSecret,
        Pagsmile pagsmile
) {

    public PaymentProperties {
        if (gateway == null || gateway.isBlank()) {
            gateway = "simulated";
        }
        if (pagsmile == null) {
            pagsmile = new Pagsmile(null, null, null, null, "/api/v1/payments");
        }
    }

    public record Pagsmile(
            String baseUrl,
            String appId,
            String apiKey,
            String secretKey,
            String createPaymentPath
    ) {
        public Pagsmile {
            if (createPaymentPath == null || createPaymentPath.isBlank()) {
                createPaymentPath = "/api/v1/payments";
            }
        }
    }
}
