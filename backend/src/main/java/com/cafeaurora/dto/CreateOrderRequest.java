package com.cafeaurora.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

@Schema(description = "Dados para criação de um pedido")
public record CreateOrderRequest(
        @Schema(description = "Nome completo do cliente", example = "Maria Silva", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "O nome do cliente é obrigatório")
        @Size(max = 150, message = "O nome do cliente deve ter no máximo 150 caracteres")
        String customerName,

        @Schema(description = "E-mail do cliente", example = "maria@email.com", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "O e-mail é obrigatório")
        @Email(message = "O e-mail informado é inválido")
        @Size(max = 180, message = "O e-mail deve ter no máximo 180 caracteres")
        String customerEmail,

        @Schema(description = "Endereço completo de entrega", example = "Rua das Flores, 123, apto 45 - São Paulo/SP",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "O endereço de entrega é obrigatório")
        @Size(max = 500, message = "O endereço deve ter no máximo 500 caracteres")
        String shippingAddress,

        @Schema(description = "Itens do pedido (mínimo 1)", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotEmpty(message = "O pedido deve conter ao menos um item")
        @Valid
        List<OrderItemRequest> items
) {
}
