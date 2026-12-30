package com.cafeaurora.payment;

import com.cafeaurora.domain.enums.PaymentStatus;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JuntosSeFazPaymentGatewayServiceTest {

    private static final String SECRET = "test-secret";
    private static final String TOKEN = "test-token";

    private final ObjectMapper objectMapper = new ObjectMapper();
    private HttpServer server;
    private final Deque<StubResponse> responses = new ArrayDeque<>();
    private final List<RecordedRequest> requests = new ArrayList<>();

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", this::handle);
        server.start();
    }

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    private void handle(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        requests.add(new RecordedRequest(
                exchange.getRequestMethod(),
                exchange.getRequestURI().toString(),
                exchange.getRequestHeaders().getFirst("Authorization"),
                body
        ));
        StubResponse response = responses.isEmpty()
                ? new StubResponse(500, "{\"error\":\"unexpected_request\"}")
                : responses.pollFirst();
        byte[] bytes = response.body().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(response.status(), bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private void enqueue(int status, String body) {
        responses.addLast(new StubResponse(status, body));
    }

    private JuntosSeFazPaymentGatewayService gateway(String baseUrl, String token) {
        PaymentProperties properties = new PaymentProperties(
                "juntossefaz",
                SECRET,
                new PaymentProperties.JuntosSeFaz(baseUrl, token, "/payments", 2_000, 2_000)
        );
        return new JuntosSeFazPaymentGatewayService(properties, objectMapper, RestClient.builder());
    }

    private JuntosSeFazPaymentGatewayService gateway() {
        return gateway("http://127.0.0.1:" + server.getAddress().getPort() + "/gateway/api/v1", TOKEN);
    }

    private GatewayChargeRequest chargeRequest(UUID orderId) {
        return new GatewayChargeRequest(orderId, new BigDecimal("109.80"), "Maria", "maria@email.com", "Pedido Café Aurora");
    }

    @Test
    void validatesTokenAndBaseUrlOnStartup() {
        JuntosSeFazPaymentGatewayService missingToken = gateway("https://example.test/gateway/api/v1", "  ");

        assertThatThrownBy(missingToken::validateConfiguration)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JUNTOSSEFAZ_TOKEN");

        JuntosSeFazPaymentGatewayService invalidUrl = gateway("ftp://example.test/gateway/api/v1", TOKEN);

        assertThatThrownBy(invalidUrl::validateConfiguration)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JUNTOSSEFAZ_BASE_URL");

        JuntosSeFazPaymentGatewayService valid = gateway();
        valid.validateConfiguration();
        assertThat(valid.provider()).isEqualTo("juntossefaz");
    }

    @Test
    void createsChargeWithBearerTokenAndMapsStagingResponse() throws Exception {
        UUID orderId = UUID.randomUUID();
        enqueue(201, """
                {
                  "id": "payments_0123456789abcdef",
                  "type": "payments",
                  "status": "pending",
                  "environment": "staging",
                  "simulated": true,
                  "pix_code": "SIMULATED_PIX_NOT_PAYABLE_payments_0123456789abcdef",
                  "checkout_url": "https://checkout.example/payments_0123456789abcdef"
                }
                """);

        GatewayChargeResult result = gateway().createCharge(chargeRequest(orderId));

        assertThat(requests).hasSize(1);
        RecordedRequest request = requests.getFirst();
        assertThat(request.method()).isEqualTo("POST");
        assertThat(request.path()).isEqualTo("/gateway/api/v1/payments");
        assertThat(request.authorization()).isEqualTo("Bearer " + TOKEN);

        JsonNode sent = objectMapper.readTree(request.body());
        assertThat(sent.get("amount").decimalValue()).isEqualByComparingTo("109.80");
        assertThat(sent.get("currency").asText()).isEqualTo("BRL");
        assertThat(sent.get("method").asText()).isEqualTo("pix");
        assertThat(sent.get("reference").asText()).isEqualTo(orderId.toString());
        assertThat(sent.get("name").asText()).isEqualTo("Maria");
        assertThat(sent.get("email").asText()).isEqualTo("maria@email.com");
        assertThat(sent.get("description").asText()).isEqualTo("Pedido Café Aurora");
        assertThat(sent.path("metadata").path("orderId").asText()).isEqualTo(orderId.toString());

        assertThat(result.externalId()).isEqualTo("payments_0123456789abcdef");
        assertThat(result.qrCode()).isEqualTo("SIMULATED_PIX_NOT_PAYABLE_payments_0123456789abcdef");
        assertThat(result.checkoutUrl()).isEqualTo("https://checkout.example/payments_0123456789abcdef");
        assertThat(result.metadata())
                .containsEntry("provider", "juntossefaz")
                .containsEntry("sandbox", true)
                .containsEntry("environment", "staging");
    }

    @Test
    void rejectsChargeResponseWithoutExternalIdOrPixCode() {
        enqueue(201, "{\"id\":\"payments_1\",\"status\":\"pending\"}");

        assertThatThrownBy(() -> gateway().createCharge(chargeRequest(UUID.randomUUID())))
                .isInstanceOf(GatewayException.class)
                .hasMessageContaining("pix_code");
    }

    @Test
    void mapsGatewayErrorStatusAndCodeToGatewayException() {
        enqueue(401, "{\"error\":\"invalid_token\"}");

        assertThatThrownBy(() -> gateway().createCharge(chargeRequest(UUID.randomUUID())))
                .isInstanceOf(GatewayException.class)
                .hasMessageContaining("HTTP 401")
                .hasMessageContaining("invalid_token");

        enqueue(503, "{\"error\":\"sandbox_unavailable\"}");

        assertThatThrownBy(() -> gateway().createCharge(chargeRequest(UUID.randomUUID())))
                .isInstanceOf(GatewayException.class)
                .hasMessageContaining("HTTP 503")
                .hasMessageContaining("sandbox_unavailable");

        enqueue(422, "{\"error\":\"invalid_amount\"}");

        assertThatThrownBy(() -> gateway().createCharge(chargeRequest(UUID.randomUUID())))
                .isInstanceOf(GatewayException.class)
                .hasMessageContaining("HTTP 422")
                .hasMessageContaining("invalid_amount");
    }

    @Test
    void simulatesOutcomeThroughGatewayActionEndpoints() throws Exception {
        enqueue(200, "{\"id\":\"payments_abc\",\"status\":\"approved\"}");
        enqueue(200, "{\"id\":\"payments_abc\",\"status\":\"declined\"}");
        enqueue(200, "{\"id\":\"payments_abc\",\"status\":\"cancelled\"}");

        JuntosSeFazPaymentGatewayService gateway = gateway();

        GatewayWebhookEvent paid = gateway.simulateOutcome("payments_abc", PaymentStatus.PAID);
        GatewayWebhookEvent failed = gateway.simulateOutcome("payments_abc", PaymentStatus.FAILED);
        GatewayWebhookEvent canceled = gateway.simulateOutcome("payments_abc", PaymentStatus.CANCELED);

        assertThat(paid.status()).isEqualTo(PaymentStatus.PAID);
        assertThat(failed.status()).isEqualTo(PaymentStatus.FAILED);
        assertThat(canceled.status()).isEqualTo(PaymentStatus.CANCELED);
        assertThat(paid.externalId()).isEqualTo("payments_abc");
        assertThat(paid.payload()).containsEntry("source", "gateway_action");

        assertThat(requests).extracting(RecordedRequest::method).containsOnly("POST");
        assertThat(requests).extracting(RecordedRequest::path).containsExactly(
                "/gateway/api/v1/payments/payments_abc/approve",
                "/gateway/api/v1/payments/payments_abc/decline",
                "/gateway/api/v1/payments/payments_abc/cancel"
        );
        assertThat(requests).allSatisfy(request -> {
            assertThat(request.authorization()).isEqualTo("Bearer " + TOKEN);
            assertThat(request.body()).contains("reason");
        });
    }

    @Test
    void rejectsSimulationForPendingOutcomeOrUnexpectedGatewayStatus() {
        JuntosSeFazPaymentGatewayService gateway = gateway();

        assertThatThrownBy(() -> gateway.simulateOutcome("payments_abc", PaymentStatus.PENDING))
                .isInstanceOf(GatewayException.class);
        assertThat(requests).isEmpty();

        enqueue(200, "{\"id\":\"payments_abc\",\"status\":\"declined\"}");

        assertThatThrownBy(() -> gateway.simulateOutcome("payments_abc", PaymentStatus.PAID))
                .isInstanceOf(GatewayException.class)
                .hasMessageContaining("FAILED")
                .hasMessageContaining("PAID");
    }

    @Test
    void parsesSignedWebhookWithGatewayStatusNames() throws Exception {
        String payload = """
                {"id":"payments_0123456789abcdef","type":"payments","reference":"order-1","status":"approved","environment":"staging","simulated":true}
                """;
        String signature = HmacSigner.sign(payload, SECRET);

        GatewayWebhookEvent event = gateway().parseAndVerifyWebhook(payload, signature);

        assertThat(event.eventId()).hasSize(64);
        assertThat(event.externalId()).isEqualTo("payments_0123456789abcdef");
        assertThat(event.status()).isEqualTo(PaymentStatus.PAID);
    }

    @Test
    void parsesSignedWebhookWithNestedDataAndExternalIdPrecedence() {
        String payload = """
                {"eventId":"evt_nested","externalId":"payments_xyz","data":{"id":"ignored","status":"declined"}}
                """;
        String signature = HmacSigner.sign(payload, SECRET);

        GatewayWebhookEvent event = gateway().parseAndVerifyWebhook(payload, signature);

        assertThat(event.eventId()).isEqualTo("evt_nested");
        assertThat(event.externalId()).isEqualTo("payments_xyz");
        assertThat(event.status()).isEqualTo(PaymentStatus.FAILED);
    }

    @Test
    void normalizesGatewayStatusesAndRejectsInvalidSignature() {
        JuntosSeFazPaymentGatewayService gateway = gateway();

        assertStatus(gateway, "pending", PaymentStatus.PENDING);
        assertStatus(gateway, "approved", PaymentStatus.PAID);
        assertStatus(gateway, "declined", PaymentStatus.FAILED);
        assertStatus(gateway, "failed", PaymentStatus.FAILED);
        assertStatus(gateway, "cancelled", PaymentStatus.CANCELED);
        assertStatus(gateway, "canceled", PaymentStatus.CANCELED);
        assertStatus(gateway, "expired", PaymentStatus.CANCELED);

        String payload = "{\"eventId\":\"evt_1\",\"externalId\":\"payments_1\",\"status\":\"approved\"}";
        assertThatThrownBy(() -> gateway.parseAndVerifyWebhook(payload, "assinatura-invalida"))
                .isInstanceOf(InvalidWebhookException.class)
                .hasMessageContaining("Assinatura");

        String unknown = "{\"eventId\":\"evt_2\",\"externalId\":\"payments_1\",\"status\":\"whatever\"}";
        assertThatThrownBy(() -> gateway.parseAndVerifyWebhook(unknown, HmacSigner.sign(unknown, SECRET)))
                .isInstanceOf(InvalidWebhookException.class)
                .hasMessageContaining("inválido");
    }

    private void assertStatus(JuntosSeFazPaymentGatewayService gateway, String rawStatus, PaymentStatus expected) {
        String payload = "{\"eventId\":\"evt_%s\",\"externalId\":\"payments_1\",\"status\":\"%s\"}"
                .formatted(rawStatus, rawStatus);
        GatewayWebhookEvent event = gateway.parseAndVerifyWebhook(payload, HmacSigner.sign(payload, SECRET));
        assertThat(event.status()).isEqualTo(expected);
    }

    private record StubResponse(int status, String body) {
    }

    private record RecordedRequest(String method, String path, String authorization, String body) {
    }
}
