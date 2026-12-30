package com.cafeaurora.payment;

import com.cafeaurora.domain.enums.PaymentStatus;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Adaptador para a API Sandbox da Pagsmile.
 * <p>
 * As credenciais são lidas exclusivamente de variáveis de ambiente (ver {@link PaymentProperties}).
 * O mapeamento de campos deve ser conferido com a documentação oficial da Pagsmile ao utilizar
 * credenciais reais; o modo padrão do projeto é {@code simulated}.
 */
@Component
@ConditionalOnProperty(prefix = "app.payment", name = "gateway", havingValue = "pagsmile")
public class PagsmilePaymentGatewayService implements PaymentGatewayService {

    public static final String PROVIDER = "pagsmile";
    private static final Logger log = LoggerFactory.getLogger(PagsmilePaymentGatewayService.class);

    private final PaymentProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public PagsmilePaymentGatewayService(PaymentProperties properties, ObjectMapper objectMapper,
                                         RestClient.Builder restClientBuilder) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.restClient = restClientBuilder.baseUrl(properties.pagsmile().baseUrl()).build();
    }

    @PostConstruct
    void validateConfiguration() {
        PaymentProperties.Pagsmile config = properties.pagsmile();
        if (isBlank(config.baseUrl()) || isBlank(config.appId()) || isBlank(config.apiKey())
                || isBlank(config.secretKey())) {
            throw new IllegalStateException(
                    "PAYMENT_GATEWAY_MODE=pagsmile exige PAGSMILE_BASE_URL, PAGSMILE_APP_ID, " +
                            "PAGSMILE_API_KEY e PAGSMILE_SECRET_KEY configurados.");
        }
        log.info("Adaptador Pagsmile configurado para baseUrl={}", config.baseUrl());
    }

    @Override
    public String provider() {
        return PROVIDER;
    }

    @Override
    public GatewayChargeResult createCharge(GatewayChargeRequest request) {
        PaymentProperties.Pagsmile config = properties.pagsmile();

        Map<String, Object> customer = new LinkedHashMap<>();
        customer.put("name", request.customerName());
        customer.put("email", request.customerEmail());

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("app_id", config.appId());
        body.put("merchant_order_id", request.orderId().toString());
        body.put("amount", request.amount());
        body.put("currency", "BRL");
        body.put("method", "PIX");
        body.put("description", request.description());
        body.put("customer", customer);

        try {
            Map<String, Object> response = restClient.post()
                    .uri(config.createPaymentPath())
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-App-Id", config.appId())
                    .header("X-Api-Key", config.apiKey())
                    .body(body)
                    .retrieve()
                    .body(new org.springframework.core.ParameterizedTypeReference<>() {
                    });

            if (response == null) {
                throw new GatewayException("Resposta vazia da Pagsmile ao criar cobrança");
            }

            String externalId = firstNonBlank(response, "id", "transaction_id", "payment_id");
            if (externalId == null) {
                throw new GatewayException("Pagsmile não retornou o identificador externo da cobrança");
            }
            String qrCode = firstNonBlank(response, "qr_code", "pix_code", "emv");
            String checkoutUrl = firstNonBlank(response, "checkout_url", "payment_url");

            Map<String, Object> metadata = new LinkedHashMap<>(response);
            metadata.put("provider", PROVIDER);
            metadata.put("sandbox", true);

            return new GatewayChargeResult(externalId, qrCode, checkoutUrl, metadata);
        } catch (GatewayException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("Falha ao criar cobrança na Pagsmile", ex);
            throw new GatewayException("Falha ao criar cobrança na Pagsmile", ex);
        }
    }

    @Override
    public GatewayWebhookEvent parseAndVerifyWebhook(String rawPayload, String signatureHeader) {
        if (!HmacSigner.isValid(rawPayload, signatureHeader, properties.webhookSecret())) {
            throw new InvalidWebhookException("Assinatura do webhook inválida");
        }
        try {
            Map<String, Object> payload = objectMapper.readValue(rawPayload, new TypeReference<>() {
            });
            String externalId = firstNonBlank(payload, "external_id", "transaction_id", "payment_id");
            String status = firstNonBlank(payload, "status", "event_type");
            String eventId = firstNonBlank(payload, "event_id", "id");

            if (externalId == null || status == null) {
                throw new InvalidWebhookException("Webhook da Pagsmile sem external_id ou status");
            }
            if (eventId == null) {
                eventId = sha256(rawPayload);
            }

            PaymentStatus paymentStatus = mapStatus(status);
            return new GatewayWebhookEvent(eventId, externalId, paymentStatus, payload);
        } catch (InvalidWebhookException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new InvalidWebhookException("Payload de webhook inválido", ex);
        }
    }

    private PaymentStatus mapStatus(String rawStatus) {
        String status = rawStatus.trim().toUpperCase(Locale.ROOT);
        return switch (status) {
            case "PAID", "APPROVED", "COMPLETED", "CONFIRMED", "SUCCESS", "PAYMENT_SUCCESS" -> PaymentStatus.PAID;
            case "FAILED", "DECLINED", "REJECTED", "ERROR", "PAYMENT_FAILED" -> PaymentStatus.FAILED;
            case "CANCELED", "CANCELLED", "EXPIRED", "CLOSED" -> PaymentStatus.CANCELED;
            case "PENDING", "PROCESSING", "WAITING_PAYMENT" -> PaymentStatus.PENDING;
            default -> throw new InvalidWebhookException("Status de webhook desconhecido: " + rawStatus);
        };
    }

    private String firstNonBlank(Map<String, Object> map, String... keys) {
        for (String key : keys) {
            Object value = map.get(key);
            if (value != null && !value.toString().isBlank()) {
                return value.toString();
            }
        }
        return null;
    }

    private String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 indisponível", ex);
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
