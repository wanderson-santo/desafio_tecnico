package com.cafeaurora.payment;

import com.cafeaurora.domain.enums.PaymentStatus;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Gateway simulado para desenvolvimento/demonstração sem credenciais reais.
 * Gera um payload Pix fake e valida webhooks assinados com HMAC-SHA256.
 */
@Component
public class SimulatedPaymentGatewayService implements PaymentGatewayService {

    public static final String PROVIDER = "simulated";

    private final PaymentProperties properties;
    private final ObjectMapper objectMapper;

    public SimulatedPaymentGatewayService(PaymentProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    public String provider() {
        return PROVIDER;
    }

    @Override
    public GatewayChargeResult createCharge(GatewayChargeRequest request) {
        String externalId = "sim_" + UUID.randomUUID().toString().replace("-", "");
        String amount = request.amount().toPlainString();
        // Payload no formato EMV Pix (fictício, apenas para demonstração/sandbox)
        String qrCode = "00020126580014BR.GOV.BCB.PIX0136" + externalId
                + "52040000530398654" + String.format("%02d", amount.length()) + amount
                + "5802BR5912CAFE AURORA6009SAO PAULO62070503***6304"
                + externalId.substring(externalId.length() - 4).toUpperCase();

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("provider", PROVIDER);
        metadata.put("sandbox", true);
        metadata.put("orderId", request.orderId().toString());
        metadata.put("generatedAt", Instant.now().toString());

        return new GatewayChargeResult(externalId, qrCode, null, metadata);
    }

    @Override
    public GatewayWebhookEvent simulateOutcome(String externalId, PaymentStatus outcome) {
        if (outcome == null || outcome == PaymentStatus.PENDING) {
            throw new GatewayException("Resultado de simulação inválido: " + outcome);
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("source", "simulation");
        payload.put("externalId", externalId);
        payload.put("outcome", outcome.name());
        return new GatewayWebhookEvent("sim_evt_" + UUID.randomUUID(), externalId, outcome, payload);
    }

    @Override
    public GatewayWebhookEvent parseAndVerifyWebhook(String rawPayload, String signatureHeader) {
        if (!HmacSigner.isValid(rawPayload, signatureHeader, properties.webhookSecret())) {
            throw new InvalidWebhookException("Assinatura do webhook inválida");
        }
        try {
            Map<String, Object> payload = objectMapper.readValue(rawPayload, new TypeReference<>() {
            });
            String eventId = asString(payload.get("eventId"));
            String externalId = asString(payload.get("externalId"));
            String status = asString(payload.get("status"));

            if (eventId == null || eventId.isBlank() || externalId == null || externalId.isBlank() || status == null) {
                throw new InvalidWebhookException("Webhook simulado deve conter eventId, externalId e status");
            }

            PaymentStatus paymentStatus;
            try {
                paymentStatus = PaymentStatus.valueOf(status.trim().toUpperCase());
            } catch (IllegalArgumentException ex) {
                throw new InvalidWebhookException("Status de pagamento desconhecido: " + status);
            }

            return new GatewayWebhookEvent(eventId, externalId, paymentStatus, payload);
        } catch (InvalidWebhookException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new InvalidWebhookException("Payload de webhook inválido", ex);
        }
    }

    private String asString(Object value) {
        return value == null ? null : value.toString();
    }
}
