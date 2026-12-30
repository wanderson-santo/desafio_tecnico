package com.cafeaurora.dto;

import com.cafeaurora.domain.Order;
import com.cafeaurora.domain.OrderItem;
import com.cafeaurora.domain.enums.OrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Schema(description = "Pedido criado")
public record OrderResponse(
        @Schema(description = "Identificador do pedido", example = "1f0c8a9e-2f2a-4a7b-9e0e-4b6a5c2d1e10")
        UUID id,
        @Schema(description = "Nome do cliente", example = "Maria Silva")
        String customerName,
        @Schema(description = "E-mail do cliente", example = "maria@email.com")
        String customerEmail,
        @Schema(description = "Endereço de entrega", example = "Rua das Flores, 123, apto 45 - São Paulo/SP")
        String shippingAddress,
        @Schema(description = "Status do pedido", example = "PENDING")
        OrderStatus status,
        @Schema(description = "Valor total do pedido em BRL", example = "109.80")
        BigDecimal totalAmount,
        @Schema(description = "Itens do pedido")
        List<OrderItemResponse> items,
        @Schema(description = "Data/hora de criação (UTC)")
        Instant createdAt,
        @Schema(description = "Data/hora da última atualização (UTC)")
        Instant updatedAt
) {

    public static OrderResponse from(Order order) {
        List<OrderItemResponse> items = order.getItems().stream()
                .map(OrderItemResponse::from)
                .toList();
        return new OrderResponse(
                order.getId(),
                order.getCustomerName(),
                order.getCustomerEmail(),
                order.getShippingAddress(),
                order.getStatus(),
                order.getTotalAmount(),
                items,
                order.getCreatedAt(),
                order.getUpdatedAt()
        );
    }

    @Schema(description = "Item do pedido")
    public record OrderItemResponse(
            @Schema(description = "Identificador do produto", example = "1")
            Long productId,
            @Schema(description = "Nome do produto no momento da compra", example = "Aurora Nascente")
            String productName,
            @Schema(description = "Preço unitário em BRL", example = "54.90")
            BigDecimal unitPrice,
            @Schema(description = "Quantidade", example = "2")
            Integer quantity,
            @Schema(description = "Subtotal do item em BRL", example = "109.80")
            BigDecimal subtotal
    ) {

        public static OrderItemResponse from(OrderItem item) {
            return new OrderItemResponse(
                    item.getProduct().getId(),
                    item.getProductName(),
                    item.getUnitPrice(),
                    item.getQuantity(),
                    item.getSubtotal()
            );
        }
    }
}
