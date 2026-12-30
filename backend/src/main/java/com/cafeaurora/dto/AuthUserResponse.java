package com.cafeaurora.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Usuário autenticado no token atual")
public record AuthUserResponse(
        @Schema(description = "Nome do usuário", example = "admin")
        String username,
        @Schema(description = "Papéis do usuário", example = "[\"ADMIN\"]")
        List<String> roles
) {
}
