package com.cafeaurora.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Item de um novo pedido")
public record OrderItemRequest(
        @Schema(description = "Identificador do produto", example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "O identificador do produto é obrigatório")
        Long productId,

        @Schema(description = "Quantidade do produto", example = "2", minimum = "1", maximum = "99",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "A quantidade é obrigatória")
        @Min(value = 1, message = "A quantidade mínima é 1")
        @Max(value = 99, message = "A quantidade máxima por item é 99")
        Integer quantity
) {
}
