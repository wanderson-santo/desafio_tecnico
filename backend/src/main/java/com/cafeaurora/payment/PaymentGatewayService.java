package com.cafeaurora.payment;

/**
 * Camada isolada de integração com gateways de pagamento.
 * Nenhum detalhe de credenciais ou protocolo da gateway vaza para o restante da aplicação.
 */
public interface PaymentGatewayService {

    /**
     * Identificador do provedor (ex.: "simulated", "pagsmile").
     */
    String provider();

    /**
     * Cria uma cobrança Pix na gateway e retorna os dados necessários para o pagamento.
     */
    GatewayChargeResult createCharge(GatewayChargeRequest request);

    /**
     * Valida a assinatura e normaliza um webhook recebido da gateway.
     *
     * @throws GatewayException se a assinatura for inválida ou o payload não puder ser interpretado
     */
    GatewayWebhookEvent parseAndVerifyWebhook(String rawPayload, String signatureHeader);
}
