package com.cafeaurora.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.auth")
public record AuthProperties(
        String adminUsername,
        String adminPassword,
        String jwtSecret,
        long tokenTtlMinutes
) {

    public static final String DEFAULT_ADMIN_USERNAME = "admin";
    public static final String DEFAULT_ADMIN_PASSWORD = "cafeaurora-admin";
    public static final String DEFAULT_JWT_SECRET = "dev-jwt-secret-change-me-at-least-32-bytes";
    public static final long DEFAULT_TOKEN_TTL_MINUTES = 60;

    public AuthProperties {
        if (adminUsername == null || adminUsername.isBlank()) {
            adminUsername = DEFAULT_ADMIN_USERNAME;
        }
        if (adminPassword == null || adminPassword.isBlank()) {
            adminPassword = DEFAULT_ADMIN_PASSWORD;
        }
        if (jwtSecret == null || jwtSecret.isBlank()) {
            jwtSecret = DEFAULT_JWT_SECRET;
        }
        if (tokenTtlMinutes <= 0) {
            tokenTtlMinutes = DEFAULT_TOKEN_TTL_MINUTES;
        }
    }
}
