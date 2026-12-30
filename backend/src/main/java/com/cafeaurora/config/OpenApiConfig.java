package com.cafeaurora.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.ExternalDocumentation;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import io.swagger.v3.oas.models.tags.Tag;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI cafeAuroraOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Café Aurora API")
                        .version("1.0.0")
                        .description("""
                                API REST da loja de cafés especiais Café Aurora.

                                Fluxo principal:
                                1. `GET /api/products` — listar o catálogo.
                                2. `POST /api/orders` — criar o pedido com validação e cálculo de total no servidor.
                                3. `POST /api/orders/{orderId}/payments` — iniciar o pagamento Pix e receber o QR Code/código copia-e-cola.
                                4. `GET /api/payments/{id}` — acompanhar o status (polling) até `PAID`, `FAILED` ou `CANCELED`.
                                5. `POST /api/payments/webhook` — callback da gateway (assinatura HMAC + idempotência).
                                6. `GET /api/payments?status=...` — histórico de transações com filtro por status.

                                Autenticação:
                                - `POST /api/auth/login` emite um JWT (Bearer) para o administrador configurado por
                                  `AUTH_ADMIN_USERNAME` e `AUTH_ADMIN_PASSWORD`.
                                - Rotas administrativas (`GET /api/payments` e `POST /api/payments/{id}/simulate`)
                                  exigem `Authorization: Bearer <token>`. No Swagger, use **Authorize**.

                                Gateways suportados via `PAYMENT_GATEWAY_MODE`:
                                - `juntossefaz` — integração com o staging do Juntos Se Faz (Bearer token somente no backend);
                                - `simulated` — fallback local sem credenciais (padrão do projeto).

                                Em ambos os modos de testes, `POST /api/payments/{id}/simulate` conclui o pagamento:
                                no `juntossefaz` ele aciona `approve`, `decline` ou `cancel` na gateway de staging;
                                no `simulated` gera o evento localmente. Nenhuma credencial secreta é exposta ao front-end.
                                """)
                        .contact(new Contact().name("Café Aurora — Desafio Técnico"))
                        .license(new License().name("MIT")))
                .externalDocs(new ExternalDocumentation()
                        .description("README do projeto (arquitetura, setup e fluxo de pagamento)")
                        .url("https://github.com/wanderson-santo/desafio_tecnico#readme"))
                .servers(List.of(
                        new Server().url("http://localhost:8080").description("Ambiente local (dev)")
                ))
                .tags(List.of(
                        new Tag().name("Autenticação").description("Login do administrador e token JWT"),
                        new Tag().name("Produtos").description("Catálogo de cafés especiais"),
                        new Tag().name("Pedidos").description("Criação e consulta de pedidos"),
                        new Tag().name("Pagamentos").description("Pagamento Pix, webhook idempotente e histórico de transações")
                ))
                .components(new Components()
                        .addSecuritySchemes("bearerAuth", new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Token JWT obtido em POST /api/auth/login")));
    }
}
