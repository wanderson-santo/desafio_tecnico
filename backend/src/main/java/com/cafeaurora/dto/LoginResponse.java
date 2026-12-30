package com.cafeaurora.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Token de acesso emitido após login válido")
public record LoginResponse(
        @Schema(description = "Token JWT para usar no header Authorization: Bearer <token>", example = "eyJhbGciOiJIUzI1NiJ9...")
        String accessToken,
        @Schema(description = "Tipo do token", example = "Bearer")
        String tokenType,
        @Schema(description = "Validade do token em segundos", example = "3600")
        long expiresIn,
        @Schema(description = "Usuário autenticado", example = "admin")
        String username
) {
}
