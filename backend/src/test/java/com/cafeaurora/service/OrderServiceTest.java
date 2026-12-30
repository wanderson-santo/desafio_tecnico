package com.cafeaurora.service;

import com.cafeaurora.domain.Order;
import com.cafeaurora.domain.Product;
import com.cafeaurora.domain.enums.OrderStatus;
import com.cafeaurora.dto.CreateOrderRequest;
import com.cafeaurora.dto.OrderItemRequest;
import com.cafeaurora.dto.OrderResponse;
import com.cafeaurora.exception.BusinessException;
import com.cafeaurora.exception.ResourceNotFoundException;
import com.cafeaurora.repository.OrderRepository;
import com.cafeaurora.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private ProductRepository productRepository;

    private OrderService orderService;

    @BeforeEach
    void setUp() {
        orderService = new OrderService(orderRepository, productRepository);
    }

    private Product product(long id, String name, String price, int stock) {
        Product product = new Product(name, "slug-" + id, "desc", "Origem", "Médio", "Notas",
                new BigDecimal(price), "http://img", stock);
        org.springframework.test.util.ReflectionTestUtils.setField(product, "id", id);
        return product;
    }

    private CreateOrderRequest request(List<OrderItemRequest> items) {
        return new CreateOrderRequest("Maria Silva", "Maria@Email.com", "Rua A, 123", items);
    }

    @Test
    void createsOrderCalculatingTotalFromDatabasePrices() {
        Product p1 = product(1L, "Aurora Nascente", "54.90", 10);
        when(productRepository.findByIdAndActiveTrue(1L)).thenReturn(Optional.of(p1));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

        OrderResponse response = orderService.create(request(List.of(new OrderItemRequest(1L, 2))));

        assertThat(response.status()).isEqualTo(OrderStatus.PENDING);
        assertThat(response.totalAmount()).isEqualByComparingTo("109.80");
        assertThat(response.customerEmail()).isEqualTo("maria@email.com");
        assertThat(response.items()).hasSize(1);
        assertThat(response.items().getFirst().productName()).isEqualTo("Aurora Nascente");
        assertThat(response.items().getFirst().subtotal()).isEqualByComparingTo("109.80");

        ArgumentCaptor<Order> captor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(captor.capture());
        assertThat(captor.getValue().getTotalAmount()).isEqualByComparingTo("109.80");
    }

    @Test
    void mergesDuplicateProductLinesBeforeCheckingStock() {
        Product p1 = product(1L, "Aurora Nascente", "10.00", 3);
        when(productRepository.findByIdAndActiveTrue(1L)).thenReturn(Optional.of(p1));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

        OrderResponse response = orderService.create(request(List.of(
                new OrderItemRequest(1L, 2),
                new OrderItemRequest(1L, 1)
        )));

        assertThat(response.items()).hasSize(1);
        assertThat(response.items().getFirst().quantity()).isEqualTo(3);
        assertThat(response.totalAmount()).isEqualByComparingTo("30.00");
    }

    @Test
    void rejectsProductNotFound() {
        when(productRepository.findByIdAndActiveTrue(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.create(request(List.of(new OrderItemRequest(99L, 1)))))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Produto");

        verify(orderRepository, never()).save(any());
    }

    @Test
    void rejectsInsufficientStock() {
        Product p1 = product(1L, "Aurora Nascente", "54.90", 2);
        when(productRepository.findByIdAndActiveTrue(1L)).thenReturn(Optional.of(p1));

        assertThatThrownBy(() -> orderService.create(request(List.of(new OrderItemRequest(1L, 3)))))
                .isInstanceOfSatisfying(BusinessException.class, ex -> {
                    assertThat(ex.getCode()).isEqualTo("INSUFFICIENT_STOCK");
                    assertThat(ex.getMessage()).contains("Aurora Nascente");
                });

        verify(orderRepository, never()).save(any());
    }
}
