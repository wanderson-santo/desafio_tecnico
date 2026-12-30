package com.cafeaurora.auth;

import com.cafeaurora.dto.LoginRequest;
import com.cafeaurora.dto.LoginResponse;
import com.cafeaurora.exception.InvalidCredentialsException;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;

@Service
public class AuthService {

    private final AuthProperties properties;
    private final JwtTokenService tokenService;

    public AuthService(AuthProperties properties, JwtTokenService tokenService) {
        this.properties = properties;
        this.tokenService = tokenService;
    }

    public LoginResponse login(LoginRequest request) {
        boolean usernameMatches = constantTimeEquals(properties.adminUsername(), request.username());
        boolean passwordMatches = constantTimeEquals(properties.adminPassword(), request.password());
        if (!(usernameMatches & passwordMatches)) {
            throw new InvalidCredentialsException("Usuário ou senha inválidos.");
        }

        JwtTokenService.IssuedToken issued = tokenService.issueAdminToken(properties.adminUsername());
        long expiresIn = Duration.between(issued.issuedAt(), issued.expiresAt()).toSeconds();
        return new LoginResponse(issued.tokenValue(), "Bearer", expiresIn, properties.adminUsername());
    }

    private static boolean constantTimeEquals(String expected, String actual) {
        if (expected == null || actual == null) {
            return false;
        }
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                actual.getBytes(StandardCharsets.UTF_8)
        );
    }
}
