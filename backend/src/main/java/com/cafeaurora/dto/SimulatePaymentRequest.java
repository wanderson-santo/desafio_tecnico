package com.cafeaurora.dto;

import com.cafeaurora.domain.enums.PaymentStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Resultado simulado de pagamento (disponível nos modos sandbox/staging: simulated ou juntossefaz)")
public record SimulatePaymentRequest(
        @Schema(description = "Status final desejado: PAID, FAILED ou CANCELED", example = "PAID",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "O resultado da simulação é obrigatório")
        PaymentStatus outcome
) {
}
