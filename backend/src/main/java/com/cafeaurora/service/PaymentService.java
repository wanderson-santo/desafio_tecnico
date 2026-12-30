package com.cafeaurora.service;

import com.cafeaurora.domain.Order;
import com.cafeaurora.domain.PaymentTransaction;
import com.cafeaurora.domain.enums.OrderStatus;
import com.cafeaurora.domain.enums.PaymentStatus;
import com.cafeaurora.dto.PageResponse;
import com.cafeaurora.dto.PaymentResponse;
import com.cafeaurora.dto.PaymentSummaryResponse;
import com.cafeaurora.dto.SimulatePaymentRequest;
import com.cafeaurora.exception.BusinessException;
import com.cafeaurora.exception.ResourceNotFoundException;
import com.cafeaurora.payment.GatewayChargeRequest;
import com.cafeaurora.payment.GatewayChargeResult;
import com.cafeaurora.payment.GatewayWebhookEvent;
import com.cafeaurora.payment.PaymentGatewayRouter;
import com.cafeaurora.payment.PaymentGatewayService;
import com.cafeaurora.repository.OrderRepository;
import com.cafeaurora.repository.PaymentTransactionRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class PaymentService {

    private final PaymentTransactionRepository paymentTransactionRepository;
    private final OrderRepository orderRepository;
    private final PaymentGatewayRouter gatewayRouter;
    private final WebhookService webhookService;

    public PaymentService(PaymentTransactionRepository paymentTransactionRepository,
                          OrderRepository orderRepository,
                          PaymentGatewayRouter gatewayRouter,
                          WebhookService webhookService) {
        this.paymentTransactionRepository = paymentTransactionRepository;
        this.orderRepository = orderRepository;
        this.gatewayRouter = gatewayRouter;
        this.webhookService = webhookService;
    }

    @Transactional
    public PaymentResponse initiatePayment(UUID orderId) {
        Order order = orderRepository.findWithItemsById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido", orderId));

        if (order.getStatus() == OrderStatus.PAID) {
            throw new BusinessException("ORDER_ALREADY_PAID", "Este pedido já foi pago.");
        }

        Optional<PaymentTransaction> latest = paymentTransactionRepository
                .findFirstByOrderIdOrderByCreatedAtDesc(orderId);
        if (latest.isPresent() && latest.get().getStatus() == PaymentStatus.PENDING) {
            return PaymentResponse.from(latest.get(), order, gatewayRouter.isSandbox());
        }

        PaymentGatewayService gateway = gatewayRouter.active();
        GatewayChargeResult charge = gateway.createCharge(new GatewayChargeRequest(
                order.getId(),
                order.getTotalAmount(),
                order.getCustomerName(),
                order.getCustomerEmail(),
                "Pedido Café Aurora " + order.getId()
        ));

        PaymentTransaction transaction = new PaymentTransaction(order, order.getTotalAmount(), gateway.provider());
        transaction.attachGatewayData(charge.externalId(), charge.qrCode(), charge.checkoutUrl(), charge.metadata());

        if (order.getStatus() != OrderStatus.PENDING) {
            order.updateStatus(OrderStatus.PENDING);
            orderRepository.save(order);
        }

        PaymentTransaction saved = paymentTransactionRepository.save(transaction);
        return PaymentResponse.from(saved, order, gatewayRouter.isSandbox());
    }

    @Transactional(readOnly = true)
    public PaymentResponse getById(UUID id) {
        PaymentTransaction transaction = paymentTransactionRepository.findWithOrderById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Transação de pagamento", id));
        return PaymentResponse.from(transaction, transaction.getOrder(), gatewayRouter.isSandbox());
    }

    @Transactional(readOnly = true)
    public PageResponse<PaymentSummaryResponse> list(PaymentStatus status, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));

        Page<PaymentTransaction> result = status == null
                ? paymentTransactionRepository.findAllBy(pageable)
                : paymentTransactionRepository.findByStatus(status, pageable);

        return PageResponse.from(result.map(PaymentSummaryResponse::from));
    }

    /**
     * Simula um webhook de pagamento no modo sandbox (PAID, FAILED ou CANCELED).
     */
    @Transactional
    public PaymentResponse simulate(UUID paymentId, SimulatePaymentRequest request) {
        if (!gatewayRouter.isSandbox()) {
            throw new BusinessException(
                    "SIMULATION_NOT_AVAILABLE",
                    "A simulação de pagamento só está disponível no modo sandbox (PAYMENT_GATEWAY_MODE=simulated)."
            );
        }

        PaymentStatus outcome = request.outcome();
        if (outcome == null || outcome == PaymentStatus.PENDING) {
            throw new BusinessException(
                    "INVALID_SIMULATION_OUTCOME",
                    "O resultado da simulação deve ser PAID, FAILED ou CANCELED."
            );
        }

        PaymentTransaction transaction = paymentTransactionRepository.findWithOrderById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Transação de pagamento", paymentId));

        if (transaction.getStatus() == outcome) {
            return PaymentResponse.from(transaction, transaction.getOrder(), true);
        }
        if (transaction.getStatus() != PaymentStatus.PENDING) {
            throw new BusinessException(
                    "PAYMENT_NOT_PENDING",
                    "O pagamento já foi finalizado com status " + transaction.getStatus() + "."
            );
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("source", "simulation");
        payload.put("paymentId", paymentId.toString());
        payload.put("outcome", outcome.name());

        String eventId = "sim_evt_" + UUID.randomUUID();
        webhookService.processEvent(new GatewayWebhookEvent(
                eventId,
                transaction.getExternalId(),
                outcome,
                payload
        ));

        return PaymentResponse.from(transaction, transaction.getOrder(), true);
    }
}
