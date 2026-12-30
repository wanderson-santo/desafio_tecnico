package com.cafeaurora.payment;

import com.cafeaurora.domain.enums.PaymentStatus;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Adaptador para a API de staging do gateway Juntos Se Faz.
 * <p>
 * Documentação oficial: <a href="https://www.juntosefaz.com.br/gateway/docs">juntosefaz.com.br/gateway/docs</a>.
 * A API é stateless (não persiste dados) e autentica via {@code Authorization: Bearer <token>}.
 * As credenciais são lidas exclusivamente de variáveis de ambiente (ver {@link PaymentProperties}).
 */
@Component
@ConditionalOnProperty(prefix = "app.payment", name = "gateway", havingValue = "juntossefaz")
public class JuntosSeFazPaymentGatewayService implements PaymentGatewayService {

    public static final String PROVIDER = "juntossefaz";
    private static final Logger log = LoggerFactory.getLogger(JuntosSeFazPaymentGatewayService.class);
    private static final String SIMULATION_REASON = "Simulação de teste — Café Aurora";

    private final PaymentProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public JuntosSeFazPaymentGatewayService(PaymentProperties properties, ObjectMapper objectMapper,
                                            RestClient.Builder restClientBuilder) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        PaymentProperties.JuntosSeFaz config = properties.juntossefaz();

        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(config.connectTimeoutMs()))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofMillis(config.readTimeoutMs()));

        String token = config.token() == null ? "" : config.token().trim();
        this.restClient = restClientBuilder
                .baseUrl(config.baseUrl())
                .requestFactory(requestFactory)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    @PostConstruct
    void validateConfiguration() {
        PaymentProperties.JuntosSeFaz config = properties.juntossefaz();
        if (isBlank(config.token())) {
            throw new IllegalStateException(
                    "PAYMENT_GATEWAY_MODE=juntossefaz exige JUNTOSSEFAZ_TOKEN configurado " +
                            "(token de staging obtido em https://www.juntosefaz.com.br/gateway/conta).");
        }
        try {
            URI baseUri = URI.create(config.baseUrl());
            String scheme = baseUri.getScheme();
            if (!baseUri.isAbsolute() || scheme == null
                    || (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))) {
                throw new IllegalArgumentException("URL sem esquema http(s)");
            }
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("JUNTOSSEFAZ_BASE_URL inválida: " + config.baseUrl(), ex);
        }
        log.info("Adaptador Juntos Se Faz configurado para baseUrl={}", config.baseUrl());
    }

    @Override
    public String provider() {
        return PROVIDER;
    }

    @Override
    public GatewayChargeResult createCharge(GatewayChargeRequest request) {
        PaymentProperties.JuntosSeFaz config = properties.juntossefaz();

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("orderId", request.orderId().toString());
        metadata.put("source", "cafe-aurora");

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("amount", request.amount());
        body.put("currency", "BRL");
        body.put("method", "pix");
        body.put("reference", request.orderId().toString());
        body.put("description", request.description());
        body.put("name", request.customerName());
        body.put("email", request.customerEmail());
        body.put("metadata", metadata);

        try {
            Map<String, Object> response = post(config.paymentsPath(), body);
            if (response == null) {
                throw new GatewayException("Resposta vazia do Juntos Se Faz ao criar cobrança");
            }

            String externalId = firstNonBlank(response, "id", "payment_id", "transaction_id");
            if (externalId == null) {
                throw new GatewayException("Juntos Se Faz não retornou o identificador externo da cobrança");
            }
            String qrCode = firstNonBlank(response, "pix_code", "qr_code", "emv");
            if (qrCode == null) {
                throw new GatewayException("Juntos Se Faz não retornou o código Pix (pix_code) da cobrança");
            }
            String checkoutUrl = firstNonBlank(response, "checkout_url", "payment_url");

            Map<String, Object> responseMetadata = new LinkedHashMap<>(response);
            responseMetadata.put("provider", PROVIDER);
            responseMetadata.put("sandbox", true);
            responseMetadata.putIfAbsent("environment", "staging");

            return new GatewayChargeResult(externalId, qrCode, checkoutUrl, responseMetadata);
        } catch (GatewayException ex) {
            throw ex;
        } catch (RestClientResponseException ex) {
            throw gatewayFailure("criar cobrança", ex);
        } catch (Exception ex) {
            log.error("Falha ao criar cobrança no Juntos Se Faz", ex);
            throw new GatewayException("Falha ao criar cobrança no Juntos Se Faz", ex);
        }
    }

    @Override
    public GatewayWebhookEvent simulateOutcome(String externalId, PaymentStatus outcome) {
        if (outcome == null || outcome == PaymentStatus.PENDING) {
            throw new GatewayException("Resultado de simulação inválido para o Juntos Se Faz: " + outcome);
        }

        String action = switch (outcome) {
            case PAID -> "approve";
            case FAILED -> "decline";
            case CANCELED -> "cancel";
            case PENDING -> throw new GatewayException("Resultado de simulação inválido: PENDING");
        };
        PaymentProperties.JuntosSeFaz config = properties.juntossefaz();
        String path = config.paymentsPath() + "/{id}/{action}";

        try {
            Map<String, Object> response = post(path, Map.of("reason", SIMULATION_REASON), externalId, action);
            if (response == null) {
                throw new GatewayException("Resposta vazia do Juntos Se Faz ao simular pagamento");
            }

            String rawStatus = firstNonBlank(response, "status");
            if (rawStatus == null) {
                throw new GatewayException("Juntos Se Faz não retornou o status da simulação");
            }
            PaymentStatus status;
            try {
                status = mapStatus(rawStatus);
            } catch (IllegalArgumentException ex) {
                throw new GatewayException("Juntos Se Faz retornou status desconhecido: " + rawStatus, ex);
            }
            if (status != outcome) {
                throw new GatewayException(
                        "Juntos Se Faz retornou status " + status + " ao solicitar " + outcome
                                + " (ação " + action + ")");
            }

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("source", "gateway_action");
            payload.put("action", action);
            payload.put("externalId", externalId);
            payload.put("requestedOutcome", outcome.name());
            payload.put("gatewayResponse", response);

            String eventId = "jsf_" + action + "_" + UUID.randomUUID();
            return new GatewayWebhookEvent(eventId, externalId, status, payload);
        } catch (GatewayException ex) {
            throw ex;
        } catch (RestClientResponseException ex) {
            throw gatewayFailure("simular pagamento", ex);
        } catch (Exception ex) {
            log.error("Falha ao simular pagamento no Juntos Se Faz", ex);
            throw new GatewayException("Falha ao simular pagamento no Juntos Se Faz", ex);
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

            Map<String, Object> source = payload;
            Object nestedData = payload.get("data");
            if (nestedData instanceof Map<?, ?> dataMap) {
                source = new LinkedHashMap<>();
                for (Map.Entry<?, ?> entry : dataMap.entrySet()) {
                    source.put(String.valueOf(entry.getKey()), entry.getValue());
                }
                for (Map.Entry<String, Object> entry : payload.entrySet()) {
                    source.putIfAbsent(entry.getKey(), entry.getValue());
                }
            }

            String externalId = firstNonBlank(source,
                    "externalId", "external_id", "payment_id", "paymentId", "transaction_id", "id");
            String status = firstNonBlank(source, "status", "event_type");
            if (externalId == null || status == null) {
                throw new InvalidWebhookException("Webhook do Juntos Se Faz sem externalId ou status");
            }
            String eventId = firstNonBlank(payload, "eventId", "event_id");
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

    private Map<String, Object> post(String path, Object body, Object... uriVariables) {
        return restClient.post()
                .uri(path, uriVariables)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {
                });
    }

    private GatewayException gatewayFailure(String operation, RestClientResponseException ex) {
        String gatewayCode = extractErrorCode(ex.getResponseBodyAsString());
        String message = "Falha ao " + operation + " no Juntos Se Faz (HTTP "
                + ex.getStatusCode().value()
                + (gatewayCode == null ? "" : ", erro=" + gatewayCode) + ")";
        log.error("{}", message, ex);
        return new GatewayException(message, ex);
    }

    private String extractErrorCode(String responseBody) {
        if (responseBody == null || responseBody.isBlank()) {
            return null;
        }
        try {
            Map<String, Object> errorBody = objectMapper.readValue(responseBody, new TypeReference<>() {
            });
            Object error = errorBody.get("error");
            return error == null ? null : error.toString();
        } catch (Exception ex) {
            return null;
        }
    }

    private PaymentStatus mapStatus(String rawStatus) {
        String status = rawStatus.trim().toLowerCase(Locale.ROOT);
        return switch (status) {
            case "paid", "approved", "confirmed", "captured", "completed", "success", "payment_success" ->
                    PaymentStatus.PAID;
            case "failed", "declined", "rejected", "error", "payment_failed" -> PaymentStatus.FAILED;
            case "canceled", "cancelled", "expired", "closed" -> PaymentStatus.CANCELED;
            case "pending", "processing", "waiting_payment" -> PaymentStatus.PENDING;
            default -> throw new IllegalArgumentException("Status de webhook desconhecido: " + rawStatus);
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
