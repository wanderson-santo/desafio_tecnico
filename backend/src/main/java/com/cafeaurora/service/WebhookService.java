package com.cafeaurora.service;

import com.cafeaurora.domain.Order;
import com.cafeaurora.domain.PaymentTransaction;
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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

@Service
public class WebhookService {

    private static final Logger log = LoggerFactory.getLogger(WebhookService.class);

    private final PaymentTransactionRepository paymentTransactionRepository;
    private final OrderRepository orderRepository;
    private final WebhookEventRepository webhookEventRepository;
    private final PaymentGatewayRouter gatewayRouter;

    public WebhookService(PaymentTransactionRepository paymentTransactionRepository,
                          OrderRepository orderRepository,
                          WebhookEventRepository webhookEventRepository,
                          PaymentGatewayRouter gatewayRouter) {
        this.paymentTransactionRepository = paymentTransactionRepository;
        this.orderRepository = orderRepository;
        this.webhookEventRepository = webhookEventRepository;
        this.gatewayRouter = gatewayRouter;
    }

    @Transactional
    public WebhookResponse processWebhook(String rawPayload, String signatureHeader) {
        GatewayWebhookEvent event = gatewayRouter.active().parseAndVerifyWebhook(rawPayload, signatureHeader);
        return processEvent(event);
    }

    /**
     * Processa um evento de pagamento de forma idempotente:
     * eventos com o mesmo eventId são registrados uma única vez (constraint unique + checagem).
     */
    @Transactional
    public WebhookResponse processEvent(GatewayWebhookEvent event) {
        Optional<WebhookEvent> existing = webhookEventRepository.findByEventId(event.eventId());
        if (existing.isPresent()) {
            WebhookEvent stored = existing.get();
            log.info("Webhook duplicado ignorado eventId={} transactionId={}", stored.getEventId(), stored.getTransactionId());
            return new WebhookResponse(
                    stored.getEventId(),
                    true,
                    true,
                    stored.getTransactionId(),
                    PaymentStatus.valueOf(stored.getStatus()),
                    "Evento já processado anteriormente (idempotência)."
            );
        }

        PaymentTransaction transaction = paymentTransactionRepository.findWithOrderByExternalId(event.externalId())
                .orElseThrow(() -> new ResourceNotFoundException("Transação de pagamento", event.externalId()));

        boolean statusApplied = false;
        if (transaction.getStatus() == PaymentStatus.PENDING && event.status() != PaymentStatus.PENDING) {
            transaction.transitionTo(event.status(), Instant.now());
            Order order = transaction.getOrder();
            order.updateStatus(toOrderStatus(event.status()));
            paymentTransactionRepository.save(transaction);
            orderRepository.save(order);
            statusApplied = true;
            log.info("Pagamento atualizado transactionId={} eventId={} status={}",
                    transaction.getId(), event.eventId(), event.status());
        }

        webhookEventRepository.save(new WebhookEvent(
                event.eventId(),
                transaction.getId(),
                event.externalId(),
                event.status().name(),
                event.payload()
        ));

        String message = statusApplied
                ? "Pagamento atualizado para " + event.status() + "."
                : "Evento registrado sem alteração de status.";
        return new WebhookResponse(
                event.eventId(),
                true,
                false,
                transaction.getId(),
                transaction.getStatus(),
                message
        );
    }

    private OrderStatus toOrderStatus(PaymentStatus paymentStatus) {
        return switch (paymentStatus) {
            case PENDING -> OrderStatus.PENDING;
            case PAID -> OrderStatus.PAID;
            case FAILED -> OrderStatus.FAILED;
            case CANCELED -> OrderStatus.CANCELED;
        };
    }
}
