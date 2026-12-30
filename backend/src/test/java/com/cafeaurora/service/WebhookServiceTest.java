package com.cafeaurora.service;

import com.cafeaurora.domain.Order;
import com.cafeaurora.domain.PaymentTransaction;
import com.cafeaurora.domain.Product;
import com.cafeaurora.domain.WebhookEvent;
import com.cafeaurora.domain.enums.OrderStatus;
import com.cafeaurora.domain.enums.PaymentStatus;
import com.cafeaurora.dto.WebhookResponse;
import com.cafeaurora.exception.ResourceNotFoundException;
import com.cafeaurora.payment.GatewayWebhookEvent;
import com.cafeaurora.payment.PaymentGatewayRouter;
import com.cafeaurora.repository.OrderRepository;
import com.cafeaurora.repository.PaymentTransactionRepository;
import com.cafeaurora.repository.WebhookEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WebhookServiceTest {

    @Mock
    private PaymentTransactionRepository paymentTransactionRepository;
    @Mock
    private OrderRepository orderRepository;
    @Mock
    private WebhookEventRepository webhookEventRepository;
    @Mock
    private PaymentGatewayRouter gatewayRouter;

    private WebhookService webhookService;

    @BeforeEach
    void setUp() {
        webhookService = new WebhookService(paymentTransactionRepository, orderRepository,
                webhookEventRepository, gatewayRouter);
    }

    private PaymentTransaction pendingTransaction() {
        Product product = new Product("Café", "cafe", "desc", "Brasil", "Médio", "notas",
                new BigDecimal("50.00"), "http://img", 10);
        Order order = new Order("Maria", "maria@email.com", "Rua A");
        order.addItem(product, 1);
        ReflectionTestUtils.setField(order, "id", UUID.randomUUID());
        PaymentTransaction tx = new PaymentTransaction(order, new BigDecimal("50.00"), "simulated");
        tx.attachGatewayData("sim_123", "pix-code", null, Map.of("sandbox", true));
        ReflectionTestUtils.setField(tx, "id", UUID.randomUUID());
        return tx;
    }

    @Test
    void processesPaymentPaidAndUpdatesOrder() {
        PaymentTransaction tx = pendingTransaction();
        when(webhookEventRepository.findByEventId("evt_1")).thenReturn(Optional.empty());
        when(paymentTransactionRepository.findWithOrderByExternalId("sim_123")).thenReturn(Optional.of(tx));

        WebhookResponse response = webhookService.processEvent(
                new GatewayWebhookEvent("evt_1", "sim_123", PaymentStatus.PAID, Map.of("status", "PAID")));

        assertThat(response.processed()).isTrue();
        assertThat(response.duplicate()).isFalse();
        assertThat(response.status()).isEqualTo(PaymentStatus.PAID);
        assertThat(tx.getStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(tx.getPaidAt()).isNotNull();
        assertThat(tx.getOrder().getStatus()).isEqualTo(OrderStatus.PAID);
        verify(paymentTransactionRepository).save(tx);
        verify(orderRepository).save(tx.getOrder());
        verify(webhookEventRepository).save(any(WebhookEvent.class));
    }

    @Test
    void processesFailureAndCancellationMappingOrderStatus() {
        PaymentTransaction failedTx = pendingTransaction();
        when(webhookEventRepository.findByEventId("evt_fail")).thenReturn(Optional.empty());
        when(paymentTransactionRepository.findWithOrderByExternalId("sim_123")).thenReturn(Optional.of(failedTx));

        WebhookResponse failed = webhookService.processEvent(
                new GatewayWebhookEvent("evt_fail", "sim_123", PaymentStatus.FAILED, Map.of()));

        assertThat(failed.status()).isEqualTo(PaymentStatus.FAILED);
        assertThat(failedTx.getOrder().getStatus()).isEqualTo(OrderStatus.FAILED);

        PaymentTransaction canceledTx = pendingTransaction();
        when(webhookEventRepository.findByEventId("evt_cancel")).thenReturn(Optional.empty());
        when(paymentTransactionRepository.findWithOrderByExternalId("sim_123")).thenReturn(Optional.of(canceledTx));

        WebhookResponse canceled = webhookService.processEvent(
                new GatewayWebhookEvent("evt_cancel", "sim_123", PaymentStatus.CANCELED, Map.of()));

        assertThat(canceled.status()).isEqualTo(PaymentStatus.CANCELED);
        assertThat(canceledTx.getOrder().getStatus()).isEqualTo(OrderStatus.CANCELED);
    }

    @Test
    void duplicateEventIsIdempotent() {
        UUID txId = UUID.randomUUID();
        WebhookEvent stored = new WebhookEvent("evt_1", txId, "sim_123", "PAID", Map.of());
        when(webhookEventRepository.findByEventId("evt_1")).thenReturn(Optional.of(stored));

        WebhookResponse response = webhookService.processEvent(
                new GatewayWebhookEvent("evt_1", "sim_123", PaymentStatus.PAID, Map.of()));

        assertThat(response.processed()).isTrue();
        assertThat(response.duplicate()).isTrue();
        assertThat(response.transactionId()).isEqualTo(txId);
        assertThat(response.status()).isEqualTo(PaymentStatus.PAID);
        verify(paymentTransactionRepository, never()).findWithOrderByExternalId(any());
        verify(paymentTransactionRepository, never()).save(any());
        verify(webhookEventRepository, never()).save(any());
    }

    @Test
    void doesNotOverwriteFinalStatusWithDifferentLateEvent() {
        PaymentTransaction tx = pendingTransaction();
        tx.transitionTo(PaymentStatus.PAID, java.time.Instant.now());
        when(webhookEventRepository.findByEventId("evt_late")).thenReturn(Optional.empty());
        when(paymentTransactionRepository.findWithOrderByExternalId("sim_123")).thenReturn(Optional.of(tx));

        WebhookResponse response = webhookService.processEvent(
                new GatewayWebhookEvent("evt_late", "sim_123", PaymentStatus.FAILED, Map.of()));

        assertThat(response.duplicate()).isFalse();
        assertThat(response.status()).isEqualTo(PaymentStatus.PAID);
        assertThat(tx.getStatus()).isEqualTo(PaymentStatus.PAID);
        verify(paymentTransactionRepository, never()).save(any());
        verify(webhookEventRepository).save(any(WebhookEvent.class));
    }

    @Test
    void throwsNotFoundForUnknownExternalId() {
        when(webhookEventRepository.findByEventId("evt_x")).thenReturn(Optional.empty());
        when(paymentTransactionRepository.findWithOrderByExternalId("unknown")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> webhookService.processEvent(
                new GatewayWebhookEvent("evt_x", "unknown", PaymentStatus.PAID, Map.of())))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
