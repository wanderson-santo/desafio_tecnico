package com.cafeaurora.dto;

import com.cafeaurora.domain.enums.PaymentStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

@Schema(description = "Resultado do processamento de um webhook")
public record WebhookResponse(
        @Schema(description = "Identificador do evento recebido", example = "evt_123")
        String eventId,
        @Schema(description = "Indica que o evento foi recebido/registrado", example = "true")
        boolean processed,
        @Schema(description = "Indica que o evento já havia sido processado (idempotência)", example = "false")
        boolean duplicate,
        @Schema(description = "Identificador interno da transação atualizada")
        UUID transactionId,
        @Schema(description = "Status atual da transação", example = "PAID")
        PaymentStatus status,
        @Schema(description = "Mensagem descritiva", example = "Pagamento atualizado para PAID.")
        String message
) {
}
