package com.cafeaurora.payment;

import com.cafeaurora.domain.Product;
import com.cafeaurora.repository.OrderRepository;
import com.cafeaurora.repository.PaymentTransactionRepository;
import com.cafeaurora.repository.ProductRepository;
import com.cafeaurora.repository.WebhookEventRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class JuntosSeFazFlowTest {

    private static final String TOKEN = "test-token";
    private static final HttpServer STUB_SERVER = startStubServer();
    private static final List<String> RECEIVED_PATHS = new CopyOnWriteArrayList<>();
    private static final List<String> RECEIVED_AUTH = new CopyOnWriteArrayList<>();
    private static final AtomicInteger PAYMENT_SEQUENCE = new AtomicInteger();

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private OrderRepository orderRepository;
    @Autowired
    private PaymentTransactionRepository paymentTransactionRepository;
    @Autowired
    private WebhookEventRepository webhookEventRepository;

    private Long productId;
    private String adminBearer;

    @DynamicPropertySource
    static void juntosSeFazProperties(DynamicPropertyRegistry registry) {
        String baseUrl = "http://127.0.0.1:" + STUB_SERVER.getAddress().getPort() + "/gateway/api/v1";
        registry.add("spring.datasource.url",
                () -> "jdbc:h2:mem:jsfflow;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1");
        registry.add("app.payment.gateway", () -> "juntossefaz");
        registry.add("app.payment.juntossefaz.token", () -> TOKEN);
        registry.add("app.payment.juntossefaz.base-url", () -> baseUrl);
    }

    private static HttpServer startStubServer() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", JuntosSeFazFlowTest::handleStubRequest);
            server.start();
            return server;
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private static void handleStubRequest(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        RECEIVED_PATHS.add(path);
        RECEIVED_AUTH.add(exchange.getRequestHeaders().getFirst("Authorization"));
        exchange.getRequestBody().readAllBytes();

        int status = 200;
        String body;
        if (path.equals("/gateway/api/v1/payments")) {
            status = 201;
            String id = "payments_stub_" + PAYMENT_SEQUENCE.incrementAndGet();
            body = """
                    {"id":"%s","type":"payments","status":"pending","environment":"staging","simulated":true,"pix_code":"SIMULATED_PIX_NOT_PAYABLE_%s"}
                    """.formatted(id, id);
        } else if (path.endsWith("/approve")) {
            body = actionResponse(path, "approved");
        } else if (path.endsWith("/decline")) {
            body = actionResponse(path, "declined");
        } else if (path.endsWith("/cancel")) {
            body = actionResponse(path, "cancelled");
        } else {
            status = 404;
            body = "{\"error\":\"endpoint_not_found\"}";
        }
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private static String actionResponse(String path, String status) {
        String[] parts = path.split("/");
        String id = parts[parts.length - 2];
        return """
                {"id":"%s","type":"payments","status":"%s","environment":"staging","simulated":true}
                """.formatted(id, status).trim();
    }

    @AfterAll
    static void stopStubServer() {
        STUB_SERVER.stop(0);
    }

    @BeforeEach
    void setUp() throws Exception {
        adminBearer = loginAsAdmin();
        webhookEventRepository.deleteAll();
        paymentTransactionRepository.deleteAll();
        orderRepository.deleteAll();
        productRepository.deleteAll();
        RECEIVED_PATHS.clear();
        RECEIVED_AUTH.clear();
        PAYMENT_SEQUENCE.set(0);

        productId = productRepository.save(new Product(
                "Aurora Nascente", "aurora-nascente",
                "Café etíope de altitude.",
                "Yirgacheffe, Etiópia", "Claro", "Jasmim e bergamota",
                new BigDecimal("54.90"), "https://images.unsplash.com/photo-1447933601403-0c6688de566e",
                10)).getId();
    }

    private String loginAsAdmin() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"admin","password":"test-admin-password"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return "Bearer " + json.get("accessToken").asText();
    }

    private String createOrder() throws Exception {
        String payload = """
                {
                  "customerName": "Maria Silva",
                  "customerEmail": "maria@email.com",
                  "shippingAddress": "Rua das Flores, 123 - São Paulo/SP",
                  "items": [{"productId": %d, "quantity": 2}]
                }
                """.formatted(productId);
        MvcResult result = mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("id").asText();
    }

    @Test
    void createsJuntosSeFazChargeAndAppliesGatewaySimulationOutcome() throws Exception {
        String orderId = createOrder();

        MvcResult paymentResult = mockMvc.perform(post("/api/orders/{orderId}/payments", orderId))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.provider").value("juntossefaz"))
                .andExpect(jsonPath("$.externalId").value("payments_stub_1"))
                .andExpect(jsonPath("$.qrCode").value("SIMULATED_PIX_NOT_PAYABLE_payments_stub_1"))
                .andExpect(jsonPath("$.checkoutUrl").doesNotExist())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.sandbox").value(true))
                .andReturn();
        String paymentId = objectMapper.readTree(paymentResult.getResponse().getContentAsString()).get("id").asText();

        assertThat(RECEIVED_PATHS).containsExactly("/gateway/api/v1/payments");
        assertThat(RECEIVED_AUTH).containsExactly("Bearer " + TOKEN);

        mockMvc.perform(post("/api/payments/{id}/simulate", paymentId).header("Authorization", adminBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"outcome\":\"PAID\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.orderStatus").value("PAID"));

        assertThat(RECEIVED_PATHS).containsExactly(
                "/gateway/api/v1/payments",
                "/gateway/api/v1/payments/payments_stub_1/approve"
        );
    }

    @Test
    void mapsFailedAndCanceledSimulationOutcomesToGatewayActions() throws Exception {
        String failedOrder = createOrder();
        MvcResult failedPayment = mockMvc.perform(post("/api/orders/{orderId}/payments", failedOrder))
                .andExpect(status().isCreated())
                .andReturn();
        String failedPaymentId = objectMapper.readTree(failedPayment.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/api/payments/{id}/simulate", failedPaymentId).header("Authorization", adminBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"outcome\":\"FAILED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.orderStatus").value("FAILED"));

        String canceledOrder = createOrder();
        MvcResult canceledPayment = mockMvc.perform(post("/api/orders/{orderId}/payments", canceledOrder))
                .andExpect(status().isCreated())
                .andReturn();
        String canceledPaymentId = objectMapper.readTree(canceledPayment.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/api/payments/{id}/simulate", canceledPaymentId).header("Authorization", adminBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"outcome\":\"CANCELED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELED"))
                .andExpect(jsonPath("$.orderStatus").value("CANCELED"));

        assertThat(RECEIVED_PATHS).containsExactly(
                "/gateway/api/v1/payments",
                "/gateway/api/v1/payments/payments_stub_1/decline",
                "/gateway/api/v1/payments",
                "/gateway/api/v1/payments/payments_stub_2/cancel"
        );
        assertThat(RECEIVED_AUTH).containsOnly("Bearer " + TOKEN);
    }
}
