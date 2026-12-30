package com.cafeaurora.payment;

import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Seleciona o gateway ativo conforme `app.payment.gateway` (simulated | juntossefaz).
 */
@Component
public class PaymentGatewayRouter {

    private final PaymentProperties properties;
    private final Map<String, PaymentGatewayService> gateways;

    public PaymentGatewayRouter(PaymentProperties properties, List<PaymentGatewayService> gatewayServices) {
        this.properties = properties;
        this.gateways = gatewayServices.stream()
                .collect(Collectors.toMap(
                        gateway -> gateway.provider().toLowerCase(Locale.ROOT),
                        Function.identity()
                ));
    }

    @PostConstruct
    void validateActiveGateway() {
        if (!gateways.containsKey(activeProvider())) {
            throw new IllegalStateException(
                    "Gateway de pagamento não suportado: '%s'. Opções: %s"
                            .formatted(properties.gateway(), gateways.keySet()));
        }
    }

    public PaymentGatewayService active() {
        return gateways.get(activeProvider());
    }

    public String activeProvider() {
        return properties.gateway().trim().toLowerCase(Locale.ROOT);
    }

    public boolean isSandbox() {
        String provider = activeProvider();
        return SimulatedPaymentGatewayService.PROVIDER.equals(provider)
                || JuntosSeFazPaymentGatewayService.PROVIDER.equals(provider);
    }
}
