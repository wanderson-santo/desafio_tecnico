package com.cafeaurora.payment;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.payment")
public record PaymentProperties(
        String gateway,
        String webhookSecret,
        JuntosSeFaz juntossefaz
) {

    public static final String DEFAULT_JUNTOSSEFAZ_BASE_URL = "https://www.juntosefaz.com.br/gateway/api/v1";
    public static final String DEFAULT_JUNTOSSEFAZ_PAYMENTS_PATH = "/payments";

    public PaymentProperties {
        if (gateway == null || gateway.isBlank()) {
            gateway = "simulated";
        }
        if (juntossefaz == null) {
            juntossefaz = new JuntosSeFaz(null, null, null, 0, 0);
        }
    }

    public record JuntosSeFaz(
            String baseUrl,
            String token,
            String paymentsPath,
            int connectTimeoutMs,
            int readTimeoutMs
    ) {
        public JuntosSeFaz {
            if (baseUrl == null || baseUrl.isBlank()) {
                baseUrl = DEFAULT_JUNTOSSEFAZ_BASE_URL;
            }
            baseUrl = baseUrl.trim();
            while (baseUrl.endsWith("/")) {
                baseUrl = baseUrl.substring(0, baseUrl.length() - 1);
            }
            if (paymentsPath == null || paymentsPath.isBlank()) {
                paymentsPath = DEFAULT_JUNTOSSEFAZ_PAYMENTS_PATH;
            }
            paymentsPath = paymentsPath.trim();
            if (!paymentsPath.startsWith("/")) {
                paymentsPath = "/" + paymentsPath;
            }
            while (paymentsPath.length() > 1 && paymentsPath.endsWith("/")) {
                paymentsPath = paymentsPath.substring(0, paymentsPath.length() - 1);
            }
            if (connectTimeoutMs <= 0) {
                connectTimeoutMs = 5_000;
            }
            if (readTimeoutMs <= 0) {
                readTimeoutMs = 10_000;
            }
        }
    }
}
