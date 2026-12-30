package com.cafeaurora.dto;

import com.cafeaurora.domain.PaymentTransaction;
import com.cafeaurora.domain.enums.OrderStatus;
import com.cafeaurora.domain.enums.PaymentStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Schema(description = "Resumo de transação para o histórico")
public record PaymentSummaryResponse(
        @Schema(description = "Identificador da transação")
        UUID id,
        @Schema(description = "Identificador do pedido")
        UUID orderId,
        @Schema(description = "Nome do cliente", example = "Maria Silva")
        String customerName,
        @Schema(description = "E-mail do cliente", example = "maria@email.com")
        String customerEmail,
        @Schema(description = "Status do pedido", example = "PAID")
        OrderStatus orderStatus,
        @Schema(description = "Valor em BRL", example = "109.80")
        BigDecimal amount,
        @Schema(description = "Status da transação", example = "PAID")
        PaymentStatus status,
        @Schema(description = "Método de pagamento", example = "PIX")
        String method,
        @Schema(description = "Provedor do gateway", example = "juntossefaz")
        String provider,
        @Schema(description = "Data/hora de criação (UTC)")
        Instant createdAt,
        @Schema(description = "Data/hora da última atualização (UTC)")
        Instant updatedAt,
        @Schema(description = "Data/hora do pagamento (UTC), quando PAID")
        Instant paidAt
) {

    public static PaymentSummaryResponse from(PaymentTransaction transaction) {
        return new PaymentSummaryResponse(
                transaction.getId(),
                transaction.getOrder().getId(),
                transaction.getOrder().getCustomerName(),
                transaction.getOrder().getCustomerEmail(),
                transaction.getOrder().getStatus(),
                transaction.getAmount(),
                transaction.getStatus(),
                transaction.getMethod(),
                transaction.getGatewayProvider(),
                transaction.getCreatedAt(),
                transaction.getUpdatedAt(),
                transaction.getPaidAt()
        );
    }
}
