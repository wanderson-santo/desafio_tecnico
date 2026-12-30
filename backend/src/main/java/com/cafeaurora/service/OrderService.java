package com.cafeaurora.service;

import com.cafeaurora.domain.Order;
import com.cafeaurora.domain.Product;
import com.cafeaurora.dto.CreateOrderRequest;
import com.cafeaurora.dto.OrderItemRequest;
import com.cafeaurora.dto.OrderResponse;
import com.cafeaurora.exception.BusinessException;
import com.cafeaurora.exception.ResourceNotFoundException;
import com.cafeaurora.repository.OrderRepository;
import com.cafeaurora.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;

    public OrderService(OrderRepository orderRepository, ProductRepository productRepository) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
    }

    @Transactional
    public OrderResponse create(CreateOrderRequest request) {
        Order order = new Order(
                request.customerName().trim(),
                request.customerEmail().trim().toLowerCase(),
                request.shippingAddress().trim()
        );

        Map<Long, Integer> quantitiesByProduct = new LinkedHashMap<>();
        for (OrderItemRequest item : request.items()) {
            quantitiesByProduct.merge(item.productId(), item.quantity(), Integer::sum);
        }

        for (Map.Entry<Long, Integer> entry : quantitiesByProduct.entrySet()) {
            Long productId = entry.getKey();
            int quantity = entry.getValue();

            Product product = productRepository.findByIdAndActiveTrue(productId)
                    .orElseThrow(() -> new ResourceNotFoundException("Produto", productId));

            if (quantity > product.getStock()) {
                throw new BusinessException(
                        "INSUFFICIENT_STOCK",
                        "Estoque insuficiente para o produto '%s'. Disponível: %d, solicitado: %d."
                                .formatted(product.getName(), product.getStock(), quantity)
                );
            }

            order.addItem(product, quantity);
        }

        Order saved = orderRepository.save(order);
        return OrderResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public OrderResponse getById(UUID id) {
        return orderRepository.findWithItemsById(id)
                .map(OrderResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido", id));
    }
}
