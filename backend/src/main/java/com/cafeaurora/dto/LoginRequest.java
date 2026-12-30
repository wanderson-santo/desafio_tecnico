package com.cafeaurora.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Credenciais do administrador")
public record LoginRequest(
        @Schema(description = "Usuário administrador", example = "admin")
        @NotBlank(message = "Informe o usuário")
        String username,

        @Schema(description = "Senha do administrador", example = "cafeaurora-admin")
        @NotBlank(message = "Informe a senha")
        String password
) {
}
