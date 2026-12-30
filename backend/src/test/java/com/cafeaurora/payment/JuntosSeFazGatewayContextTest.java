package com.cafeaurora.payment;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "app.payment.gateway=juntossefaz",
        "app.payment.juntossefaz.token=test-token",
        "app.payment.juntossefaz.base-url=http://127.0.0.1:9/gateway/api/v1"
})
@ActiveProfiles("test")
class JuntosSeFazGatewayContextTest {

    @Autowired
    private PaymentGatewayRouter paymentGatewayRouter;

    @Test
    void activatesJuntosSeFazAdapterWhenConfigured() {
        assertThat(paymentGatewayRouter.activeProvider()).isEqualTo("juntossefaz");
        assertThat(paymentGatewayRouter.active()).isInstanceOf(JuntosSeFazPaymentGatewayService.class);
        assertThat(paymentGatewayRouter.isSandbox()).isTrue();
    }
}
