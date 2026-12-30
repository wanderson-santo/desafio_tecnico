package com.cafeaurora.payment;

import com.cafeaurora.domain.enums.PaymentStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SimulatedPaymentGatewayServiceTest {

    private static final String SECRET = "test-secret";
    private SimulatedPaymentGatewayService gateway;

    @BeforeEach
    void setUp() {
        PaymentProperties properties = new PaymentProperties("simulated", SECRET,
                new PaymentProperties.JuntosSeFaz(null, null, null, 0, 0));
        gateway = new SimulatedPaymentGatewayService(properties, new ObjectMapper());
    }

    @Test
    void createsChargeWithExternalIdQrCodeAndSandboxMetadata() {
        GatewayChargeResult result = gateway.createCharge(new GatewayChargeRequest(
                UUID.randomUUID(), new BigDecimal("109.80"), "Maria", "maria@email.com", "Pedido"));

        assertThat(result.externalId()).startsWith("sim_");
        assertThat(result.qrCode()).contains("BR.GOV.BCB.PIX");
        assertThat(result.metadata()).containsEntry("sandbox", true);
        assertThat(result.metadata()).containsEntry("provider", "simulated");
    }

    @Test
    void parsesValidSignedWebhook() {
        String payload = "{\"eventId\":\"evt_1\",\"externalId\":\"sim_abc\",\"status\":\"PAID\"}";
        String signature = HmacSigner.sign(payload, SECRET);

        GatewayWebhookEvent event = gateway.parseAndVerifyWebhook(payload, signature);

        assertThat(event.eventId()).isEqualTo("evt_1");
        assertThat(event.externalId()).isEqualTo("sim_abc");
        assertThat(event.status()).isEqualTo(PaymentStatus.PAID);
    }

    @Test
    void acceptsSignatureWithSha256Prefix() {
        String payload = "{\"eventId\":\"evt_2\",\"externalId\":\"sim_abc\",\"status\":\"FAILED\"}";
        String signature = "sha256=" + HmacSigner.sign(payload, SECRET);

        GatewayWebhookEvent event = gateway.parseAndVerifyWebhook(payload, signature);

        assertThat(event.status()).isEqualTo(PaymentStatus.FAILED);
    }

    @Test
    void rejectsInvalidSignature() {
        String payload = "{\"eventId\":\"evt_1\",\"externalId\":\"sim_abc\",\"status\":\"PAID\"}";

        assertThatThrownBy(() -> gateway.parseAndVerifyWebhook(payload, "assinatura-invalida"))
                .isInstanceOf(InvalidWebhookException.class)
                .hasMessageContaining("Assinatura");
    }

    @Test
    void createsSyntheticWebhookEventForSandboxSimulation() {
        GatewayWebhookEvent event = gateway.simulateOutcome("sim_abc", PaymentStatus.CANCELED);

        assertThat(event.eventId()).startsWith("sim_evt_");
        assertThat(event.externalId()).isEqualTo("sim_abc");
        assertThat(event.status()).isEqualTo(PaymentStatus.CANCELED);
        assertThat(event.payload()).containsEntry("source", "simulation");
    }

    @Test
    void rejectsUnknownStatus() {
        String payload = "{\"eventId\":\"evt_3\",\"externalId\":\"sim_abc\",\"status\":\"WHATEVER\"}";
        String signature = HmacSigner.sign(payload, SECRET);

        assertThatThrownBy(() -> gateway.parseAndVerifyWebhook(payload, signature))
                .isInstanceOf(InvalidWebhookException.class)
                .hasMessageContaining("Status");
    }
}
