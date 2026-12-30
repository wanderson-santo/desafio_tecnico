package com.cafeaurora.dto;

import com.cafeaurora.domain.Order;
import com.cafeaurora.domain.PaymentTransaction;
import com.cafeaurora.domain.enums.OrderStatus;
import com.cafeaurora.domain.enums.PaymentStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Schema(description = "Transação de pagamento Pix")
public record PaymentResponse(
        @Schema(description = "Identificador da transação", example = "8d1e7b8a-2f8f-4b6a-9f25-9d1b2c3e4f50")
        UUID id,
        @Schema(description = "Identificador do pedido", example = "1f0c8a9e-2f2a-4a7b-9e0e-4b6a5c2d1e10")
        UUID orderId,
        @Schema(description = "Nome do cliente", example = "Maria Silva")
        String customerName,
        @Schema(description = "E-mail do cliente", example = "maria@email.com")
        String customerEmail,
        @Schema(description = "Status do pedido", example = "PENDING")
        OrderStatus orderStatus,
        @Schema(description = "Valor em BRL", example = "109.80")
        BigDecimal amount,
        @Schema(description = "Status da transação", example = "PENDING")
        PaymentStatus status,
        @Schema(description = "Método de pagamento", example = "PIX")
        String method,
        @Schema(description = "Provedor do gateway", example = "juntossefaz", allowableValues = {"juntossefaz", "simulated"})
        String provider,
        @Schema(description = "Identificador externo da cobrança na gateway", example = "payments_0123456789abcdef")
        String externalId,
        @Schema(description = "Código Pix copia-e-cola para geração do QR Code")
        String qrCode,
        @Schema(description = "URL de checkout da gateway, quando disponível")
        String checkoutUrl,
        @Schema(description = "Metadados retornados pela gateway")
        Map<String, Object> metadata,
        @Schema(description = "Indica se o modo sandbox/staging está ativo (simulated ou juntossefaz)", example = "true")
        boolean sandbox,
        @Schema(description = "Data/hora de criação (UTC)")
        Instant createdAt,
        @Schema(description = "Data/hora da última atualização (UTC)")
        Instant updatedAt,
        @Schema(description = "Data/hora do pagamento (UTC), quando PAID")
        Instant paidAt
) {

    public static PaymentResponse from(PaymentTransaction transaction, Order order, boolean sandbox) {
        return new PaymentResponse(
                transaction.getId(),
                order.getId(),
                order.getCustomerName(),
                order.getCustomerEmail(),
                order.getStatus(),
                transaction.getAmount(),
                transaction.getStatus(),
                transaction.getMethod(),
                transaction.getGatewayProvider(),
                transaction.getExternalId(),
                transaction.getQrCode(),
                transaction.getCheckoutUrl(),
                transaction.getMetadata(),
                sandbox,
                transaction.getCreatedAt(),
                transaction.getUpdatedAt(),
                transaction.getPaidAt()
        );
    }
}
