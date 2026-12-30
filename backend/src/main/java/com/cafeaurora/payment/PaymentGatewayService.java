package com.cafeaurora.payment;

import com.cafeaurora.domain.enums.PaymentStatus;

/**
 * Camada isolada de integração com gateways de pagamento.
 * Nenhum detalhe de credenciais ou protocolo da gateway vaza para o restante da aplicação.
 */
public interface PaymentGatewayService {

    /**
     * Identificador do provedor (ex.: "simulated", "juntossefaz").
     */
    String provider();

    /**
     * Cria uma cobrança Pix na gateway e retorna os dados necessários para o pagamento.
     */
    GatewayChargeResult createCharge(GatewayChargeRequest request);

    /**
     * Dispara uma ação de simulação no ambiente sandbox/staging da gateway
     * (aprovar, recusar ou cancelar) e retorna o evento normalizado correspondente.
     */
    GatewayWebhookEvent simulateOutcome(String externalId, PaymentStatus outcome);

    /**
     * Valida a assinatura e normaliza um webhook recebido pela nossa API.
     *
     * @throws InvalidWebhookException se a assinatura for inválida ou o payload não puder ser interpretado
     */
    GatewayWebhookEvent parseAndVerifyWebhook(String rawPayload, String signatureHeader);
}
