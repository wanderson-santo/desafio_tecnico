package com.cafeaurora.service;

import com.cafeaurora.domain.Order;
import com.cafeaurora.domain.PaymentTransaction;
import com.cafeaurora.domain.Product;
import com.cafeaurora.domain.enums.OrderStatus;
import com.cafeaurora.domain.enums.PaymentStatus;
import com.cafeaurora.dto.PaymentResponse;
import com.cafeaurora.dto.SimulatePaymentRequest;
import com.cafeaurora.exception.BusinessException;
import com.cafeaurora.payment.GatewayChargeRequest;
import com.cafeaurora.payment.GatewayChargeResult;
import com.cafeaurora.payment.GatewayWebhookEvent;
import com.cafeaurora.payment.PaymentGatewayRouter;
import com.cafeaurora.payment.PaymentGatewayService;
import com.cafeaurora.repository.OrderRepository;
import com.cafeaurora.repository.PaymentTransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private PaymentTransactionRepository paymentTransactionRepository;
    @Mock
    private OrderRepository orderRepository;
    @Mock
    private PaymentGatewayRouter gatewayRouter;
    @Mock
    private PaymentGatewayService gateway;
    @Mock
    private WebhookService webhookService;

    private PaymentService paymentService;

    @BeforeEach
    void setUp() {
        paymentService = new PaymentService(paymentTransactionRepository, orderRepository, gatewayRouter, webhookService);
    }

    private Order order(OrderStatus status) {
        Product product = new Product("Aurora", "aurora", "desc", "Etiópia", "Claro", "notas",
                new BigDecimal("54.90"), "http://img", 10);
        Order order = new Order("Maria", "maria@email.com", "Rua A");
        order.addItem(product, 2);
        order.updateStatus(status);
        ReflectionTestUtils.setField(order, "id", UUID.randomUUID());
        return order;
    }

    @Test
    void initiatesPaymentCreatingPendingTransactionWithGatewayData() {
        Order order = order(OrderStatus.PENDING);
        when(orderRepository.findWithItemsById(order.getId())).thenReturn(Optional.of(order));
        when(paymentTransactionRepository.findFirstByOrderIdOrderByCreatedAtDesc(order.getId()))
                .thenReturn(Optional.empty());
        when(gatewayRouter.active()).thenReturn(gateway);
        when(gatewayRouter.isSandbox()).thenReturn(true);
        when(gateway.provider()).thenReturn("simulated");
        when(gateway.createCharge(any(GatewayChargeRequest.class))).thenReturn(new GatewayChargeResult(
                "sim_abc", "pix-code", null, Map.of("sandbox", true)));
        when(paymentTransactionRepository.save(any(PaymentTransaction.class))).thenAnswer(invocation -> {
            PaymentTransaction tx = invocation.getArgument(0);
            ReflectionTestUtils.setField(tx, "id", UUID.randomUUID());
            ReflectionTestUtils.setField(tx, "createdAt", Instant.now());
            ReflectionTestUtils.setField(tx, "updatedAt", Instant.now());
            return tx;
        });

        PaymentResponse response = paymentService.initiatePayment(order.getId());

        assertThat(response.id()).isNotNull();
        assertThat(response.orderId()).isEqualTo(order.getId());
        assertThat(response.amount()).isEqualByComparingTo("109.80");
        assertThat(response.status()).isEqualTo(PaymentStatus.PENDING);
        assertThat(response.externalId()).isEqualTo("sim_abc");
        assertThat(response.qrCode()).isEqualTo("pix-code");
        assertThat(response.sandbox()).isTrue();

        ArgumentCaptor<PaymentTransaction> captor = ArgumentCaptor.forClass(PaymentTransaction.class);
        verify(paymentTransactionRepository).save(captor.capture());
        assertThat(captor.getValue().getGatewayProvider()).isEqualTo("simulated");
        assertThat(captor.getValue().getExternalId()).isEqualTo("sim_abc");
    }

    @Test
    void reusesExistingPendingTransaction() {
        Order order = order(OrderStatus.PENDING);
        PaymentTransaction pending = new PaymentTransaction(order, order.getTotalAmount(), "simulated");
        pending.attachGatewayData("sim_existing", "pix-existing", null, Map.of());
        UUID txId = UUID.randomUUID();
        ReflectionTestUtils.setField(pending, "id", txId);
        when(orderRepository.findWithItemsById(order.getId())).thenReturn(Optional.of(order));
        when(paymentTransactionRepository.findFirstByOrderIdOrderByCreatedAtDesc(order.getId()))
                .thenReturn(Optional.of(pending));
        when(gatewayRouter.isSandbox()).thenReturn(true);

        PaymentResponse response = paymentService.initiatePayment(order.getId());

        assertThat(response.id()).isEqualTo(txId);
        assertThat(response.externalId()).isEqualTo("sim_existing");
        verify(gateway, never()).createCharge(any());
        verify(paymentTransactionRepository, never()).save(any());
    }

    @Test
    void rejectsPaymentForAlreadyPaidOrder() {
        Order order = order(OrderStatus.PAID);
        when(orderRepository.findWithItemsById(order.getId())).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> paymentService.initiatePayment(order.getId()))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo("ORDER_ALREADY_PAID"));
    }

    @Test
    void retryAfterFailureResetsOrderToPendingAndCreatesNewTransaction() {
        Order order = order(OrderStatus.FAILED);
        PaymentTransaction failed = new PaymentTransaction(order, order.getTotalAmount(), "simulated");
        failed.transitionTo(PaymentStatus.FAILED, Instant.now());
        failed.attachGatewayData("sim_old", "old", null, Map.of());
        when(orderRepository.findWithItemsById(order.getId())).thenReturn(Optional.of(order));
        when(paymentTransactionRepository.findFirstByOrderIdOrderByCreatedAtDesc(order.getId()))
                .thenReturn(Optional.of(failed));
        when(gatewayRouter.active()).thenReturn(gateway);
        when(gatewayRouter.isSandbox()).thenReturn(true);
        when(gateway.provider()).thenReturn("simulated");
        when(gateway.createCharge(any())).thenReturn(new GatewayChargeResult("sim_new", "new-code", null, Map.of()));
        when(paymentTransactionRepository.save(any())).thenAnswer(invocation -> {
            PaymentTransaction tx = invocation.getArgument(0);
            ReflectionTestUtils.setField(tx, "id", UUID.randomUUID());
            return tx;
        });

        PaymentResponse response = paymentService.initiatePayment(order.getId());

        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(response.externalId()).isEqualTo("sim_new");
        assertThat(response.status()).isEqualTo(PaymentStatus.PENDING);
        verify(orderRepository).save(order);
    }

    @Test
    void simulateRequiresSandboxMode() {
        when(gatewayRouter.isSandbox()).thenReturn(false);

        assertThatThrownBy(() -> paymentService.simulate(UUID.randomUUID(), new SimulatePaymentRequest(PaymentStatus.PAID)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo("SIMULATION_NOT_AVAILABLE"));
    }

    @Test
    void simulateRejectsPendingOutcome() {
        when(gatewayRouter.isSandbox()).thenReturn(true);

        assertThatThrownBy(() -> paymentService.simulate(UUID.randomUUID(), new SimulatePaymentRequest(PaymentStatus.PENDING)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo("INVALID_SIMULATION_OUTCOME"));
    }

    @Test
    void simulateTransitionsPendingTransactionThroughWebhookService() {
        Order order = order(OrderStatus.PENDING);
        PaymentTransaction tx = new PaymentTransaction(order, order.getTotalAmount(), "simulated");
        tx.attachGatewayData("sim_abc", "pix-code", null, Map.of());
        UUID txId = UUID.randomUUID();
        ReflectionTestUtils.setField(tx, "id", txId);
        when(gatewayRouter.isSandbox()).thenReturn(true);
        when(gatewayRouter.active()).thenReturn(gateway);
        when(gateway.simulateOutcome("sim_abc", PaymentStatus.PAID)).thenReturn(
                new GatewayWebhookEvent("sim_evt_test", "sim_abc", PaymentStatus.PAID, Map.of("source", "simulation")));
        when(paymentTransactionRepository.findWithOrderById(txId)).thenReturn(Optional.of(tx));
        doAnswer(invocation -> {
            GatewayWebhookEvent event = invocation.getArgument(0);
            tx.transitionTo(event.status(), Instant.now());
            order.updateStatus(OrderStatus.PAID);
            return null;
        }).when(webhookService).processEvent(any(GatewayWebhookEvent.class));

        PaymentResponse response = paymentService.simulate(txId, new SimulatePaymentRequest(PaymentStatus.PAID));

        assertThat(response.status()).isEqualTo(PaymentStatus.PAID);
        assertThat(response.orderStatus()).isEqualTo(OrderStatus.PAID);
        ArgumentCaptor<GatewayWebhookEvent> captor = ArgumentCaptor.forClass(GatewayWebhookEvent.class);
        verify(webhookService).processEvent(captor.capture());
        assertThat(captor.getValue().externalId()).isEqualTo("sim_abc");
        assertThat(captor.getValue().status()).isEqualTo(PaymentStatus.PAID);
    }

    @Test
    void simulateRejectsWhenTransactionAlreadyFinalizedWithDifferentStatus() {
        Order order = order(OrderStatus.PAID);
        PaymentTransaction tx = new PaymentTransaction(order, order.getTotalAmount(), "simulated");
        tx.transitionTo(PaymentStatus.PAID, Instant.now());
        UUID txId = UUID.randomUUID();
        ReflectionTestUtils.setField(tx, "id", txId);
        when(gatewayRouter.isSandbox()).thenReturn(true);
        when(paymentTransactionRepository.findWithOrderById(txId)).thenReturn(Optional.of(tx));

        assertThatThrownBy(() -> paymentService.simulate(txId, new SimulatePaymentRequest(PaymentStatus.FAILED)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo("PAYMENT_NOT_PENDING"));
    }
}
