package com.cafeaurora;

import com.cafeaurora.domain.Product;
import com.cafeaurora.payment.HmacSigner;
import com.cafeaurora.repository.OrderRepository;
import com.cafeaurora.repository.PaymentTransactionRepository;
import com.cafeaurora.repository.ProductRepository;
import com.cafeaurora.repository.WebhookEventRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OrderPaymentFlowTest {

    private static final String WEBHOOK_SECRET = "test-webhook-secret";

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

    private Long auroraId;
    private String adminBearer;

    @BeforeEach
    void setUp() throws Exception {
        adminBearer = loginAsAdmin();
        webhookEventRepository.deleteAll();
        paymentTransactionRepository.deleteAll();
        orderRepository.deleteAll();
        productRepository.deleteAll();

        List<Product> products = productRepository.saveAll(List.of(
                new Product("Aurora Nascente", "aurora-nascente",
                        "Café etíope de altitude, lavado e com acidez vibrante.",
                        "Yirgacheffe, Etiópia", "Claro", "Jasmim, bergamota e pêssego branco",
                        new BigDecimal("54.90"), "https://images.unsplash.com/photo-1447933601403-0c6688de566e",
                        5),
                new Product("Colina Doce", "colina-doce",
                        "Blend brasileiro do Cerrado Mineiro com corpo aveludado.",
                        "Mogiana, Brasil", "Médio", "Chocolate ao leite, caramelo e avelã",
                        new BigDecimal("39.90"), "https://images.unsplash.com/photo-1495474472287-4d71bcdd2085",
                        3),
                new Product("Fogo Baixo", "fogo-baixo",
                        "Café guatemalteco de corpo encorpado.",
                        "Antigua, Guatemala", "Escuro", "Chocolate amargo, especiarias e melaço",
                        new BigDecimal("48.50"), "https://images.unsplash.com/photo-1442512595331-e89e73853f31",
                        2)
        ));
        auroraId = products.stream().filter(p -> p.getSlug().equals("aurora-nascente")).findFirst().orElseThrow().getId();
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

    private ResultActionsWrapper createOrder(long productId, int quantity) throws Exception {
        String body = """
                {
                  "customerName": "Maria Silva",
                  "customerEmail": "maria@email.com",
                  "shippingAddress": "Rua das Flores, 123 - São Paulo/SP",
                  "items": [{"productId": %d, "quantity": %d}]
                }
                """.formatted(productId, quantity);
        MvcResult result = mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return new ResultActionsWrapper(json.get("id").asText(), json);
    }

    private JsonNode initiatePayment(String orderId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/orders/{orderId}/payments", orderId))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.sandbox").value(true))
                .andExpect(jsonPath("$.qrCode", notNullValue()))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private record ResultActionsWrapper(String id, JsonNode body) {
    }

    @Test
    void listsFiltersAndFindsProducts() throws Exception {
        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[*].name", hasItem("Aurora Nascente")));

        mockMvc.perform(get("/api/products").param("search", "Etiópia"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].slug").value("aurora-nascente"));

        mockMvc.perform(get("/api/products").param("roast", "Escuro"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name").value("Fogo Baixo"));

        mockMvc.perform(get("/api/products/{id}", auroraId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(54.90));

        mockMvc.perform(get("/api/products/{id}", 999999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void createsOrderAndValidatesInput() throws Exception {
        ResultActionsWrapper created = createOrder(auroraId, 2);

        assertThat(created.body().get("totalAmount").decimalValue()).isEqualByComparingTo("109.80");
        assertThat(created.body().get("status").asText()).isEqualTo("PENDING");
        assertThat(created.body().get("items")).hasSize(1);

        mockMvc.perform(get("/api/orders/{id}", created.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(created.id()))
                .andExpect(jsonPath("$.totalAmount").value(109.80))
                .andExpect(jsonPath("$.items[0].productName").value("Aurora Nascente"));

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "customerName": "",
                                  "customerEmail": "email-invalido",
                                  "shippingAddress": "",
                                  "items": []
                                }
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors.customerName").exists())
                .andExpect(jsonPath("$.errors.customerEmail").exists())
                .andExpect(jsonPath("$.errors.items").exists());

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ isso não é json }"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));

        mockMvc.perform(get("/api/orders/{id}", "00000000-0000-0000-0000-000000000000"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void rejectsOrderWithInsufficientStock() throws Exception {
        String body = """
                {
                  "customerName": "Maria Silva",
                  "customerEmail": "maria@email.com",
                  "shippingAddress": "Rua das Flores, 123",
                  "items": [{"productId": %d, "quantity": 6}]
                }
                """.formatted(auroraId);

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_STOCK"))
                .andExpect(jsonPath("$.detail", containsString("Aurora Nascente")));
    }

    @Test
    void completesPaymentFlowViaSimulationAndReflectsStatusEverywhere() throws Exception {
        String orderId = createOrder(auroraId, 2).id();

        MvcResult paymentResult = mockMvc.perform(post("/api/orders/{orderId}/payments", orderId))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", notNullValue()))
                .andExpect(jsonPath("$.orderId").value(orderId))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.amount").value(109.80))
                .andExpect(jsonPath("$.externalId", containsString("sim_")))
                .andExpect(jsonPath("$.qrCode", notNullValue()))
                .andExpect(jsonPath("$.sandbox").value(true))
                .andReturn();
        JsonNode payment = objectMapper.readTree(paymentResult.getResponse().getContentAsString());
        String paymentId = payment.get("id").asText();

        // Reutiliza a transação PENDING ao iniciar novamente
        MvcResult reusedResult = mockMvc.perform(post("/api/orders/{orderId}/payments", orderId))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode reused = objectMapper.readTree(reusedResult.getResponse().getContentAsString());
        assertThat(reused.get("id").asText()).isEqualTo(paymentId);

        mockMvc.perform(get("/api/payments/{id}", paymentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"));

        mockMvc.perform(post("/api/payments/{id}/simulate", paymentId).header("Authorization", adminBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"outcome\":\"PAID\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.orderStatus").value("PAID"))
                .andExpect(jsonPath("$.paidAt", notNullValue()));

        mockMvc.perform(get("/api/payments/{id}", paymentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));

        mockMvc.perform(get("/api/orders/{id}", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));

        mockMvc.perform(post("/api/orders/{orderId}/payments", orderId))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ORDER_ALREADY_PAID"));

        mockMvc.perform(post("/api/payments/{id}/simulate", paymentId).header("Authorization", adminBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"outcome\":\"FAILED\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PAYMENT_NOT_PENDING"));
    }

    @Test
    void processesSignedWebhookIdempotentlyAndFiltersHistory() throws Exception {
        String orderId = createOrder(auroraId, 1).id();
        JsonNode payment = initiatePayment(orderId);
        String paymentId = payment.get("id").asText();
        String externalId = payment.get("externalId").asText();

        String payload = """
                {"eventId":"evt_test_1","externalId":"%s","status":"PAID"}
                """.formatted(externalId).trim();
        String signature = HmacSigner.sign(payload, WEBHOOK_SECRET);

        mockMvc.perform(post("/api/payments/webhook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Signature", signature)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.processed").value(true))
                .andExpect(jsonPath("$.duplicate").value(false))
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.transactionId").value(paymentId));

        // Reenvio do mesmo evento: idempotente
        mockMvc.perform(post("/api/payments/webhook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Signature", signature)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.processed").value(true))
                .andExpect(jsonPath("$.duplicate").value(true))
                .andExpect(jsonPath("$.transactionId").value(paymentId));

        mockMvc.perform(get("/api/payments").header("Authorization", adminBearer).param("status", "PAID"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(paymentId))
                .andExpect(jsonPath("$.content[0].customerName").value("Maria Silva"))
                .andExpect(jsonPath("$.content[0].orderStatus").value("PAID"));

        mockMvc.perform(get("/api/payments").header("Authorization", adminBearer).param("status", "FAILED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/api/payments").header("Authorization", adminBearer).param("status", "INVALIDO"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void rejectsWebhookWithInvalidSignatureOrUnknownTransaction() throws Exception {
        String orderId = createOrder(auroraId, 1).id();
        JsonNode payment = initiatePayment(orderId);
        String externalId = payment.get("externalId").asText();

        String payload = """
                {"eventId":"evt_bad_sig","externalId":"%s","status":"PAID"}
                """.formatted(externalId).trim();

        mockMvc.perform(post("/api/payments/webhook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Signature", "assinatura-invalida")
                        .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_WEBHOOK"));

        String unknownPayload = """
                {"eventId":"evt_unknown","externalId":"sim_inexistente","status":"PAID"}
                """.trim();
        mockMvc.perform(post("/api/payments/webhook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Signature", HmacSigner.sign(unknownPayload, WEBHOOK_SECRET))
                        .content(unknownPayload))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void failedPaymentAllowsRetryAndCancellationUpdatesOrder() throws Exception {
        String orderId = createOrder(auroraId, 1).id();
        JsonNode firstPayment = initiatePayment(orderId);
        String firstPaymentId = firstPayment.get("id").asText();

        mockMvc.perform(post("/api/payments/{id}/simulate", firstPaymentId).header("Authorization", adminBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"outcome\":\"FAILED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.orderStatus").value("FAILED"));

        JsonNode secondPayment = initiatePayment(orderId);
        assertThat(secondPayment.get("id").asText()).isNotEqualTo(firstPaymentId);
        assertThat(secondPayment.get("status").asText()).isEqualTo("PENDING");

        mockMvc.perform(post("/api/payments/{id}/simulate", secondPayment.get("id").asText()).header("Authorization", adminBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"outcome\":\"CANCELED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELED"))
                .andExpect(jsonPath("$.orderStatus").value("CANCELED"));

        mockMvc.perform(get("/api/orders/{id}", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELED"));

        mockMvc.perform(get("/api/payments").header("Authorization", adminBearer).param("size", "1").param("page", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2));
    }
}
