# Café Aurora — Loja de Cafés Especiais com Pagamento Pix

Aplicação web full stack desenvolvida para o desafio técnico de Estágio Full Stack. O **Café Aurora** é uma loja fictícia de cafés especiais com catálogo, carrinho, checkout validado, pagamento via **Pix**, acompanhamento de transações em tempo real e **autenticação administrativa com JWT** para o histórico e a simulação de pagamentos.

**Deploy em produção:** https://cafe-aurora-rho.vercel.app — front-end React, API Spring Boot e PostgreSQL (Neon) publicados na Vercel com fluxo Pix ativo no staging do Juntos Se Faz.

**Objetivo:** entregar um fluxo completo ponta a ponta — catálogo → pedido → cobrança Pix → confirmação via webhook (ou simulação sandbox) → histórico de transações — com arquitetura em camadas bem separada, validação estrita, documentação OpenAPI, testes automatizados, logs estruturados, Docker Compose e nenhuma credencial secreta exposta no front-end.

---

## Sumário

- [Funcionalidades](#funcionalidades)
- [Stack tecnológica](#stack-tecnológica)
- [Arquitetura](#arquitetura)
- [Como rodar o projeto](#como-rodar-o-projeto)
- [Deploy em produção](#deploy-em-produção)
- [Variáveis de ambiente](#variáveis-de-ambiente)
- [Gateway de pagamento e fluxo Pix](#gateway-de-pagamento-e-fluxo-pix)
- [API REST e Swagger](#api-rest-e-swagger)
- [Testes automatizados](#testes-automatizados)
- [Logs estruturados e tratamento de erros](#logs-estruturados-e-tratamento-de-erros)
- [Decisões de projeto](#decisões-de-projeto)
- [Transparência sobre uso de IA](#transparência-sobre-uso-de-ia)
- [Histórico de commits](#histórico-de-commits)

---

## Funcionalidades

**Loja e experiência do usuário**
- Catálogo responsivo de cafés com busca por nome/origem/notas, filtro por torra e estados de loading, vazio e erro.
- Carrinho lateral persistido em `localStorage`, com controle de quantidade limitado ao estoque.
- Checkout com validação no cliente (React Hook Form + Zod) e no servidor (Bean Validation).
- Tela de pagamento Pix com **QR Code**, código **copia-e-cola**, botão de copiar, polling automático do status e retry manual.
- Tratamento visual para estados `PENDING`, `PAID`, `FAILED` e `CANCELED`, incluindo nova tentativa de pagamento após falha/cancelamento.
- Histórico de transações com filtro por status (`PENDING`, `PAID`, `FAILED`, `CANCELED`), paginação e atualização automática de transações pendentes.
- Área administrativa com tela de login, rota protegida, logout e token JWT mantido em `sessionStorage` (some ao fechar a aba); a simulação de pagamentos só é exibida para administradores autenticados.
- Acessibilidade: navegação por teclado, foco visível, labels, `aria-invalid`, `aria-live`, `role="alert"` e link "Pular para o conteúdo".

**Back-end**
- API REST em camadas: Controller → Service → Repository (Spring Data JPA) → PostgreSQL com migrações Flyway e seed de 6 cafés.
- Validação estrita de entrada com Bean Validation e erros no padrão **RFC 7807 (`application/problem+json`)**.
- Tratamento global de erros com status semânticos: `200`, `201`, `400`, `404`, `422`, `500`.
- Persistência de `products`, `orders`, `order_items`, `payment_transactions` e `webhook_events`.
- Camada isolada de pagamento (`PaymentGatewayService`) com provedor **simulado** e adaptador **Juntos Se Faz (staging)**.
- Webhook com validação de assinatura **HMAC-SHA256** e **idempotência** por `eventId` (checagem + constraint única no banco).
- Documentação Swagger/OpenAPI com schemas, exemplos, parâmetros e códigos de resposta.
- Logs estruturados em JSON com `requestId` por requisição (MDC) e resumo de acesso HTTP.
- Autenticação stateless com **Spring Security + OAuth2 Resource Server**: login do administrador emite JWT HS256 assinado no backend, credenciais por variáveis de ambiente e rotas administrativas protegidas por perfil `ADMIN`.
- Actuator health check para orquestração no Docker Compose.

---

## Stack tecnológica

| Camada | Tecnologias |
| --- | --- |
| Back-end | Java 21, Spring Boot 3.5.16, Spring Web, Spring Security + OAuth2 Resource Server (JWT HS256), Spring Data JPA, Hibernate 6, Flyway, PostgreSQL 16, Bean Validation, Springdoc OpenAPI (Swagger UI), Logback + Logstash Encoder |
| Front-end | React 19, TypeScript, Vite 8, Tailwind CSS 3, React Router 7, TanStack Query 5, React Hook Form, Zod, `qrcode.react`, Lucide Icons |
| Testes | JUnit 5, Mockito, Spring Boot Test + MockMvc + H2 (backend); Vitest, Testing Library, jsdom (frontend) |
| Infra | Docker multi-stage, Docker Compose (PostgreSQL + API + Nginx servindo o SPA e fazendo proxy de `/api`); em produção, Vercel Services (Container Runtime) + Neon PostgreSQL via Marketplace |

---

## Arquitetura

Monorepo com responsabilidades separadas:

```text
desafio_tecnico/
├── vercel.json                 # Vercel Services: containers frontend + backend e rewrites /api, /actuator
├── .vercelignore               # não envia segredos/artefatos locais no upload do deploy
├── docker-compose.yml          # PostgreSQL + backend + frontend
├── .env.example                # variáveis do Compose (copiar para .env)
├── backend/
│   ├── Dockerfile              # build Maven + runtime JRE Alpine
│   ├── .env.example
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/cafeaurora/
│       │   ├── auth/           # AuthService, JWT HS256, handlers 401/403, properties
│       │   ├── config/         # SecurityConfig, OpenAPI, CORS, filtro de requestId
│       │   ├── controller/     # REST: autenticação, produtos, pedidos, pagamentos/webhook
│       │   ├── domain/         # entidades JPA + enums de status
│       │   ├── dto/            # records de request/response + validação
│       │   ├── exception/      # exceções + GlobalExceptionHandler (ProblemDetail)
│       │   ├── payment/        # PaymentGatewayService, provider simulado, Juntos Se Faz, HMAC, properties
│       │   ├── repository/     # Spring Data JPA
│       │   └── service/        # regras de negócio: pedido, pagamento, webhook
│       ├── main/resources/
│       │   ├── application.yml
│       │   ├── logback-spring.xml
│       │   └── db/migration/   # V1__init_schema.sql, V2__seed_products.sql
│       └── test/               # testes unitários + integração MockMvc
└── frontend/
    ├── Dockerfile              # build Node + runtime Nginx
    ├── nginx.conf              # SPA fallback + proxy /api -> backend:8080 (resolução dinâmica via DNS do Docker)
    ├── .env.example
    ├── src/
    │   ├── components/         # Layout, CartDrawer, ProductCard, StatusBadge, States, ProtectedRoute
    │   ├── context/            # CartContext (carrinho + localStorage), AuthContext (JWT + sessionStorage)
    │   ├── hooks/              # useDebouncedValue
    │   ├── lib/                # api, authToken, formatação, schemas Zod, payload de checkout
    │   └── pages/              # Catalog, Checkout, Payment, Transactions, Login, NotFound
    └── vite.config.ts          # proxy /api em dev + configuração Vitest
```

### Fluxo de uma compra

```text
Navegador (React)
   │  1. GET /api/products
   │  2. POST /api/orders            (dados do cliente + itens)
   │  3. POST /api/orders/{id}/payments
   ▼
API Spring Boot ──► PostgreSQL
   │  cria pedido PENDING e transação PENDING
   │  4. PaymentGatewayService.createCharge(...)
   ▼
Gateway (simulated local | Juntos Se Faz staging)
   │  retorna externalId + qrCode Pix (+ checkoutUrl)
   ▼
API devolve QR Code/copia-e-cola ao navegador
   │
   │  5. Navegador faz polling em GET /api/payments/{id} a cada 2,5s
   │
   │  6. Gateway envia POST /api/payments/webhook (ou botão sandbox chama
   │     POST /api/payments/{id}/simulate, que gera o mesmo evento internamente)
   ▼
WebhookService valida assinatura HMAC, aplica transição idempotente e
atualiza payment_transactions + orders; o polling reflete o novo status.
```

### Modelo de dados

- **products** — catálogo (`name`, `slug`, `origin`, `roast`, `notes`, `price`, `image_url`, `stock`, `active`).
- **orders** — pedido (`customer_name`, `customer_email`, `shipping_address`, `status`, `total_amount`).
- **order_items** — itens com snapshot de `product_name` e `unit_price`, quantidade e subtotal.
- **payment_transactions** — tentativa de pagamento (`order_id`, `amount`, `status`, `method`, `gateway_provider`, `external_id`, `qr_code`, `checkout_url`, `metadata` JSONB, `paid_at`).
- **webhook_events** — eventos processados (`event_id` único, `transaction_id`, `external_id`, `status`, `payload` JSONB, `processed_at`) para garantir idempotência.

Transições de status:
- Transação: `PENDING → PAID | FAILED | CANCELED` (estado final não é sobrescrito por eventos posteriores).
- Pedido acompanha a transação: `PENDING`, `PAID`, `FAILED`, `CANCELED`.
- Após `FAILED`/`CANCELED`, o cliente pode gerar uma **nova** transação para o mesmo pedido; a transação `PENDING` existente é reaproveitada (mesmo QR Code); pedido `PAID` não aceita novo pagamento (`422 ORDER_ALREADY_PAID`).

### Autenticação e autorização

- **Fluxo público (compra):** catálogo, criação de pedido, início do Pix, consulta de transação, webhook e login são públicos — o cliente final não precisa de conta.
- **Fluxo administrativo:** `GET /api/payments` (histórico completo) e `POST /api/payments/{id}/simulate` exigem `Authorization: Bearer <token>` com perfil `ADMIN`. `GET /api/auth/me` retorna o usuário autenticado.
- **Login:** `POST /api/auth/login` recebe `{"username":"...","password":"..."}`, compara as credenciais configuradas em `AUTH_ADMIN_USERNAME` / `AUTH_ADMIN_PASSWORD` em tempo constante e emite um JWT **HS256** assinado com `AUTH_JWT_SECRET`, com emissor `cafe-aurora-api`, subject do usuário e claim `roles: ["ADMIN"]`. A validade é `AUTH_TOKEN_TTL_MINUTES` (padrão 60 min).
- **Sem estado no servidor:** a API não cria sessão nem cookie; cada requisição administrativa valida o JWT. Sem token, token inválido/expirado ou assinatura incorreta → `401 UNAUTHORIZED` em RFC 7807; sem o perfil exigido → `403 FORBIDDEN`.
- **Front-end:** o token fica em `sessionStorage` (`cafe-aurora-admin-token-v1`) e é enviado como `Bearer` somente nas chamadas administrativas. A rota `/transacoes` é protegida por `ProtectedRoute` e redireciona para `/login`, preservando o destino original; o botão de simulação na tela de pagamento só aparece para administradores autenticados.
- **Credenciais de desenvolvimento:** `admin` / `cafeaurora-admin` (defaults de `.env.example`). Em produção, defina `AUTH_ADMIN_PASSWORD` e `AUTH_JWT_SECRET` (mínimo 32 bytes) próprios por variável de ambiente; nenhum segredo é embutido no bundle do front-end.
- **Swagger:** faça login em `POST /api/auth/login`, copie o `accessToken`, clique em **Authorize** e informe o token para testar as rotas administrativas com **Try it out**.

---

## Como rodar o projeto

### Opção 1 — Docker Compose (recomendado)

Pré-requisitos: Docker 20+ com Docker Compose v2.

```bash
# na raiz do projeto
cp .env.example .env
# opcional: para usar o staging do Juntos Se Faz, preencha JUNTOSSEFAZ_TOKEN
# e altere PAYMENT_GATEWAY_MODE=juntossefaz no .env
# opcional: troque AUTH_ADMIN_PASSWORD e AUTH_JWT_SECRET no .env
docker compose up --build
```

Serviços sobem com healthchecks e ordem de dependência (`db` saudável → `backend` saudável → `frontend`):

| Serviço | URL |
| --- | --- |
| Front-end (Nginx) | http://localhost:3000 |
| API REST | http://localhost:8080/api |
| Swagger UI | http://localhost:8080/api/docs |
| OpenAPI JSON | http://localhost:8080/api/docs-json |
| Health check | http://localhost:8080/actuator/health |
| PostgreSQL | `localhost:5432` (`cafeaurora` / `cafeaurora` / senha do `.env`) |

O Nginx do front-end faz proxy de `/api` para `http://backend:8080`, então o navegador conversa apenas com `http://localhost:3000`.

Acesso administrativo local (padrão de desenvolvimento): usuário `admin`, senha `cafeaurora-admin`. Entre em **Admin** no topo da página (`/login`) para acessar `/transacoes` e os botões de simulação do sandbox.

Para derrubar e limpar volumes:

```bash
docker compose down -v
```

> O `docker-compose.yml` foi validado com `docker compose config`. A subida completa via Compose não pôde ser executada neste ambiente porque o daemon Docker não estava ativo; back-end e front-end foram validados separadamente (testes, build de produção, execução real contra PostgreSQL 17 local) e os dois Dockerfiles foram construídos e executados com sucesso na Vercel Container Runtime durante o deploy de produção (ver [Transparência sobre uso de IA](#transparência-sobre-uso-de-ia)).

### Opção 2 — Rodando localmente (sem Docker)

Pré-requisitos: Java 21, Node.js 20+ (recomendado 22), PostgreSQL 16+.

**1. Banco de dados**

Suba um PostgreSQL e crie o banco/usuário (ou use apenas o banco do Compose: `docker compose up -d db`):

```sql
CREATE USER cafeaurora WITH PASSWORD 'cafeaurora_dev_password';
CREATE DATABASE cafeaurora OWNER cafeaurora;
```

As migrações Flyway e o seed do catálogo rodam automaticamente ao iniciar a API.

**2. Back-end** (`http://localhost:8080`)

```bash
cd backend
cp .env.example .env
# Os defaults de application.yml já funcionam com o PostgreSQL local acima (modo simulated).
# Para usar o staging do Juntos Se Faz, preencha JUNTOSSEFAZ_TOKEN e mude
# PAYMENT_GATEWAY_MODE=juntossefaz no .env local.
# Para sobrescrever, exporte as variáveis do .env (o Spring lê variáveis de ambiente):
set -a && source .env && set +a

./mvnw spring-boot:run
# ou: ./mvnw -DskipTests package && java -jar target/cafe-aurora-api-1.0.0.jar
```

**3. Front-end** (`http://localhost:5173`)

```bash
cd frontend
cp .env.example .env
npm install
npm run dev
```

Em desenvolvimento o Vite faz proxy de `/api` para `http://localhost:8080` (configurável por `VITE_PROXY_TARGET` em `vite.config.ts`). O build de produção é gerado com `npm run build` e servido com `npm run preview`.

---

## Deploy em produção

| Recurso | URL |
| --- | --- |
| Aplicação (front-end) | https://cafe-aurora-rho.vercel.app |
| Login administrativo | https://cafe-aurora-rho.vercel.app/login |
| API REST | https://cafe-aurora-rho.vercel.app/api |
| Swagger UI | https://cafe-aurora-rho.vercel.app/api/docs |
| OpenAPI JSON | https://cafe-aurora-rho.vercel.app/api/docs-json |
| Health check | https://cafe-aurora-rho.vercel.app/actuator/health |

**Topologia:** um único projeto Vercel (`cafe-aurora`) com **Services + Container Runtime**:

- `frontend` — imagem Nginx com o build Vite/React (`frontend/Dockerfile`), serve o SPA e faz fallback das rotas React.
- `backend` — imagem Java 21 com o JAR Spring Boot (`backend/Dockerfile`), escuta em `:8080` e aplica as migrações Flyway no startup.
- `Neon PostgreSQL` — banco gratuito provisionado pelo Marketplace da Vercel e conectado ao projeto.
- `vercel.json` — declara os dois serviços e os rewrites `/api/*` e `/actuator/*` para o serviço `backend`; o restante cai no `frontend`. Assim o navegador fala com uma única origem (sem CORS no fluxo normal) e o Nginx do front-end não precisa resolver `backend` na Vercel; o proxy dinâmico via DNS do Docker continua valendo para o Compose local.

**Variáveis de produção configuradas na Vercel (Production):** `SPRING_DATASOURCE_URL` (JDBC do Neon com `sslmode=require`), `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` (Sensitive), `SPRING_DATASOURCE_HIKARI_*` (pool reduzido para caber no plano gratuito), `SERVER_PORT=8080`, `PORT=8080`, `APP_CORS_ALLOWED_ORIGINS=https://cafe-aurora-rho.vercel.app,https://cafe-aurora-*.vercel.app,...`, `AUTH_ADMIN_USERNAME`, `AUTH_ADMIN_PASSWORD` (Sensitive), `AUTH_JWT_SECRET` (Sensitive, gerado aleatoriamente com 48 bytes), `AUTH_TOKEN_TTL_MINUTES`, `PAYMENT_GATEWAY_MODE=juntossefaz`, `PAYMENT_WEBHOOK_SECRET` (Sensitive, gerado aleatoriamente), `JUNTOSSEFAZ_*` (com `JUNTOSSEFAZ_TOKEN` Sensitive, nunca versionado) e `VITE_API_URL=/api`. Nenhum valor secreto está no repositório.

**Credenciais administrativas da demonstração:** `admin` / `cafeaurora-admin` (mesmo default de desenvolvimento; o JWT é assinado com segredo aleatório exclusivo da produção).

**Observações da Vercel Container Runtime:** a primeira requisição após um período ocioso pode levar ~10–20 s (cold start do container Spring Boot + JVM); as requisições seguintes levam menos de 1 s. O compute gratuito do Neon pode suspender quando ocioso e retoma automaticamente na primeira conexão.

**Redeploy:**

```bash
npx vercel --prod
```

---

## Variáveis de ambiente

Nenhuma credencial real está versionada. Os arquivos `.env` estão no `.gitignore`; apenas os `.env.example` são commitados.

### Raiz — `.env.example` (Docker Compose)

| Variável | Default | Descrição |
| --- | --- | --- |
| `POSTGRES_DB` | `cafeaurora` | Nome do banco criado no container |
| `POSTGRES_USER` | `cafeaurora` | Usuário do PostgreSQL |
| `POSTGRES_PASSWORD` | `cafeaurora_dev_password` | Senha do PostgreSQL (troque em produção) |
| `POSTGRES_PORT` | `5432` | Porta publicada do banco no host |
| `BACKEND_PORT` | `8080` | Porta publicada da API |
| `FRONTEND_PORT` | `3000` | Porta publicada do front-end (Nginx) |
| `APP_CORS_ALLOWED_ORIGINS` | `http://localhost:3000,http://localhost:5173,http://127.0.0.1:3000,http://127.0.0.1:5173,https://cafe-aurora-*.vercel.app` | Origens/padrões permitidos para chamadas diretas à API (aceita curingas como `https://cafe-aurora-*.vercel.app` para aliases de produção/preview da Vercel) |
| `AUTH_ADMIN_USERNAME` | `admin` | Usuário administrador para `POST /api/auth/login` |
| `AUTH_ADMIN_PASSWORD` | `cafeaurora-admin` | Senha do administrador (troque em produção) |
| `AUTH_JWT_SECRET` | `dev-jwt-secret-change-me-at-least-32-bytes` | Segredo HMAC-SHA256 para assinar/validar os JWTs (mínimo 32 bytes) |
| `AUTH_TOKEN_TTL_MINUTES` | `60` | Validade do token JWT em minutos |
| `PAYMENT_GATEWAY_MODE` | `simulated` | `simulated` (sem credenciais) ou `juntossefaz` (staging real) |
| `PAYMENT_WEBHOOK_SECRET` | `dev-webhook-secret-change-me` | Segredo HMAC-SHA256 para validar `X-Signature` dos webhooks |
| `JUNTOSSEFAZ_BASE_URL` | `https://www.juntosefaz.com.br/gateway/api/v1` | Base URL da API de staging do Juntos Se Faz |
| `JUNTOSSEFAZ_TOKEN` | *(vazio)* | Token pessoal Bearer do Juntos Se Faz (obrigatório no modo `juntossefaz`; nunca commitar) |
| `JUNTOSSEFAZ_PAYMENTS_PATH` | `/payments` | Path de criação/ação de cobranças |
| `JUNTOSSEFAZ_CONNECT_TIMEOUT_MS` | `5000` | Timeout de conexão HTTP com a gateway (ms) |
| `JUNTOSSEFAZ_READ_TIMEOUT_MS` | `10000` | Timeout de leitura HTTP com a gateway (ms) |
| `VITE_API_URL` | `/api` | Build arg do front-end (URL base da API no navegador) |

### Back-end — `backend/.env.example`

Contém as mesmas variáveis de aplicação com os nomes lidos pelo Spring:

`SERVER_PORT`, `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `APP_CORS_ALLOWED_ORIGINS`, `AUTH_ADMIN_USERNAME`, `AUTH_ADMIN_PASSWORD`, `AUTH_JWT_SECRET`, `AUTH_TOKEN_TTL_MINUTES`, `PAYMENT_GATEWAY_MODE`, `PAYMENT_WEBHOOK_SECRET`, `JUNTOSSEFAZ_BASE_URL`, `JUNTOSSEFAZ_TOKEN`, `JUNTOSSEFAZ_PAYMENTS_PATH`, `JUNTOSSEFAZ_CONNECT_TIMEOUT_MS`, `JUNTOSSEFAZ_READ_TIMEOUT_MS`.

Os valores têm defaults seguros para desenvolvimento em `application.yml` via placeholders `${VAR:default}`. Ao subir com `PAYMENT_GATEWAY_MODE=juntossefaz`, a aplicação **falha no startup** com mensagem clara se `JUNTOSSEFAZ_TOKEN` estiver vazio ou `JUNTOSSEFAZ_BASE_URL` for inválida. Se `AUTH_JWT_SECRET` tiver menos de 32 bytes, a aplicação falha no startup com orientação para corrigir o segredo.

### Front-end — `frontend/.env.example`

| Variável | Default | Descrição |
| --- | --- | --- |
| `VITE_API_URL` | `/api` | Prefixo das chamadas HTTP do cliente (`src/lib/api.ts`). Em dev/produção o proxy encaminha `/api` ao back-end |
| `VITE_PROXY_TARGET` | `http://localhost:8080` | Apenas desenvolvimento: alvo do proxy do Vite |

> **Regra de segurança:** `JUNTOSSEFAZ_TOKEN`, `PAYMENT_WEBHOOK_SECRET`, `AUTH_ADMIN_PASSWORD` e `AUTH_JWT_SECRET` existem somente no back-end/Compose. O bundle do front-end contém apenas `VITE_*` (públicas). Todo o fluxo de pagamento e a autenticação passam pela nossa API.

---

## Gateway de pagamento e fluxo Pix

### Escolha: Juntos Se Faz (staging) + modo simulado

A integração principal usa a API de **staging do Juntos Se Faz** (`https://www.juntosefaz.com.br/gateway/api/v1`, documentação em `https://www.juntosefaz.com.br/gateway/docs`). O ambiente de staging é **stateless/simulado**: não persiste dados, aceita apenas dados fictícios, ignora campos desconhecidos, limita 120 requisições por minuto por IP e autentica via `Authorization: Bearer <token>`. A criação (`POST /payments`) devolve `id`, `status`, `environment`, `simulated`, `created_at` e `pix_code` (código fictício `SIMULATED_PIX_NOT_PAYABLE_...`, não pagável). A integração fica isolada atrás da interface `PaymentGatewayService`:

- `SimulatedPaymentGatewayService` (`provider = simulated`) — **modo padrão do projeto**, útil para rodar sem token. Gera `externalId` (`sim_...`), um payload Pix fictício no formato EMV e metadados de sandbox; simula o resultado localmente sem chamar serviço externo.
- `JuntosSeFazPaymentGatewayService` (`provider = juntossefaz`, ativado por `PAYMENT_GATEWAY_MODE=juntossefaz`) — adaptador HTTP com `RestClient` + `JdkClientHttpRequestFactory` usando `JUNTOSSEFAZ_BASE_URL`, `JUNTOSSEFAZ_TOKEN`, `JUNTOSSEFAZ_PAYMENTS_PATH` e timeouts configuráveis. Envia `POST /payments` com `amount`, `currency: "BRL"`, `method: "pix"`, `reference` (id do pedido), dados do cliente e metadados; lê `id` e `pix_code`; mapeia erros HTTP (`400`, `401`, `404`, `413`, `422`, `429`, `5xx`) e de rede para `GatewayException` incluindo o código `error` retornado pela gateway; normaliza status (`approved`/`confirmed`/`captured`/`paid` → `PAID`, `declined`/`failed`/`rejected` → `FAILED`, `cancelled`/`canceled`/`expired` → `CANCELED`, `pending`/`processing` → `PENDING`). Exige token não vazio e URL `http(s)` no startup.
- `PaymentGatewayRouter` seleciona o provedor ativo e informa se o modo sandbox/staging está habilitado (`simulated` ou `juntossefaz`), controlando o campo `sandbox` da resposta e os controles de simulação no front-end.

**Simulação de desfecho no staging:** como a documentação do Juntos Se Faz não descreve entrega de callback/webhook (apenas um recurso mock de CRUD em `/webhooks`), o fluxo local mantém `POST /api/payments/webhook` com HMAC-SHA256 (`X-Signature`) e idempotência por `eventId`. Para demonstrar o ciclo completo no front-end, `POST /api/payments/{id}/simulate` com `{"outcome":"PAID"|"FAILED"|"CANCELED"}`:

- em `simulated`, gera um `GatewayWebhookEvent` local;
- em `juntossefaz`, chama `POST /payments/{externalId}/approve|decline|cancel` no staging, valida o status retornado e aplica o evento normalizado pelo mesmo `WebhookService.processEvent`.

> A rota de simulação é administrativa: exige JWT com perfil `ADMIN` (obtido em `POST /api/auth/login`). No front-end, os botões só aparecem para o administrador autenticado.

> **Validação contra o staging real:** o adaptador também foi exercitado contra o staging oficial com o token pessoal configurado apenas em variáveis de ambiente (`.env` local e variável Sensitive na Vercel, nunca versionado): `POST /payments` retornou `201` com `environment: staging` e `pix_code` fictício, e o fluxo de aplicação criou pedido, cobrança e transação `PENDING` (`provider: juntossefaz`); a simulação administrativa acionou a ação no staging e atualizou o pagamento para `PAID`. Isso foi validado tanto localmente quanto no deploy de produção (`https://cafe-aurora-rho.vercel.app`), com pedido → cobrança → login admin → simulação `PAID` → transação e pedido `PAID`. Os testes automatizados continuam usando um servidor HTTP local que replica o contrato, sem depender de rede ou do token.
>
> **Custo da credencial (comunicação exigida pelo edital):** a obtenção da credencial de API do Juntos Se Faz teve custo de **R$ 9,90**, arcado pelo candidato. Conforme o enunciado, essa cobrança é informada no momento do envio do teste e o valor deve ser reembolsado integralmente pela organização. O uso do staging em si é simulado/stateless e não gerou cobranças por transação.

### Como o front-end inicia o pagamento

1. `POST /api/orders` — cria o pedido no back-end (preços e total calculados no servidor a partir do banco; nunca confia no preço enviado pelo cliente).
2. `POST /api/orders/{orderId}/payments` — cria/retoma a transação `PENDING` e solicita a cobrança à gateway ativa. Retorna `{ id, status, amount, qrCode, checkoutUrl, externalId, provider, sandbox, ... }`.
3. O front-end renderiza o QR Code (`qrcode.react`) e o código copia-e-cola.
4. `GET /api/payments/{id}` — polling a cada 2,5 s enquanto `PENDING`.
5. Atualização de status:
   - **Webhook:** `POST /api/payments/webhook` com header `X-Signature` (`HMAC-SHA256` hexadecimal do corpo bruto; também aceita prefixo `sha256=`). Assinatura inválida → `400 INVALID_WEBHOOK`. Aceita `externalId`/`id`/`payment_id`/`transaction_id` e status tanto no padrão interno (`PAID`/`FAILED`/`CANCELED`) quanto nos nomes da gateway (`approved`, `declined`, `cancelled`, `expired` etc.).
   - **Sandbox/staging (`simulated` ou `juntossefaz`):** `POST /api/payments/{id}/simulate` com `{"outcome":"PAID" | "FAILED" | "CANCELED"}` e token de administrador. Em `simulated` gera um `GatewayWebhookEvent` local; em `juntossefaz` aciona `approve`/`decline`/`cancel` no staging e aplica o resultado pelo mesmo `WebhookService.processEvent`, exercitando a mesma regra de idempotência.
6. **Idempotência:** `webhook_events.event_id` tem constraint única; se o mesmo `eventId` chegar novamente, a API responde `200` com `duplicate: true` sem aplicar nova transição. Eventos fora de ordem ou para transação já finalizada são registrados sem sobrescrever o status final.
7. O histórico `GET /api/payments?status=...` (protegido por JWT `ADMIN`) reflete imediatamente a mudança.

### Exemplo de webhook assinado

```bash
PAYLOAD='{"eventId":"evt_123","externalId":"sim_abc","status":"PAID"}'
SIG=$(printf '%s' "$PAYLOAD" | openssl dgst -sha256 -hmac "dev-webhook-secret-change-me" -hex | awk '{print $NF}')

curl -X POST http://localhost:8080/api/payments/webhook \
  -H 'Content-Type: application/json' \
  -H "X-Signature: $SIG" \
  -d "$PAYLOAD"
```

---

## API REST e Swagger

**Swagger UI local:** http://localhost:8080/api/docs (redireciona para `/api/swagger-ui/index.html`)  
**Swagger UI em produção:** https://cafe-aurora-rho.vercel.app/api/docs  
**OpenAPI JSON:** http://localhost:8080/api/docs-json (ou `https://cafe-aurora-rho.vercel.app/api/docs-json`)

O servidor do OpenAPI é relativo à origem (`/`), então o **Try it out** funciona tanto em `localhost:8080` quanto na URL pública da Vercel.

A documentação descreve todos os endpoints, parâmetros, schemas com exemplos, respostas de sucesso e erros (`ProblemDetail`).

| Método | Endpoint | Autenticação | Descrição | Sucessos |
| --- | --- | --- | --- | --- |
| `POST` | `/api/auth/login` | Pública | Autentica o administrador e emite JWT Bearer | `200` · `401` · `422` |
| `GET` | `/api/auth/me` | `Bearer` | Retorna usuário e papéis do token atual | `200` · `401` |
| `GET` | `/api/products?search=&roast=` | Pública | Lista cafés ativos com busca e filtro por torra | `200` |
| `GET` | `/api/products/{id}` | Pública | Detalha um café | `200` · `404` |
| `POST` | `/api/orders` | Pública | Cria pedido com validação e cálculo de total no servidor | `201` · `400` · `422` |
| `GET` | `/api/orders/{id}` | Pública | Consulta pedido e itens | `200` · `404` |
| `POST` | `/api/orders/{orderId}/payments` | Pública | Inicia (ou reaproveita) pagamento Pix do pedido | `201` · `404` · `422` · `500` |
| `GET` | `/api/payments/{id}` | Pública | Consulta transação (polling do front-end) | `200` · `404` |
| `GET` | `/api/payments?status=&page=&size=` | `Bearer` `ADMIN` | Histórico paginado com filtro por status | `200` · `400` · `401` · `403` |
| `POST` | `/api/payments/webhook` | HMAC | Recebe webhook da gateway (HMAC + idempotência) | `200` · `400` · `404` |
| `POST` | `/api/payments/{id}/simulate` | `Bearer` `ADMIN` | Simula retorno de pagamento no modo sandbox | `200` · `401` · `403` · `404` · `422` |

### Teste rápido via curl (modo simulado)

```bash
# 1. Catálogo (público)
curl -s http://localhost:8080/api/products

# 2. Criar pedido (público; use um productId retornado acima)
curl -s -X POST http://localhost:8080/api/orders \
  -H 'Content-Type: application/json' \
  -d '{
    "customerName":"Maria Silva",
    "customerEmail":"maria@email.com",
    "shippingAddress":"Rua das Flores, 123 - São Paulo/SP",
    "items":[{"productId":1,"quantity":2}]
  }'

# 3. Iniciar pagamento (público; substitua {orderId})
curl -s -X POST http://localhost:8080/api/orders/{orderId}/payments

# 4. Login do administrador (credenciais de desenvolvimento)
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"cafeaurora-admin"}' | sed -E 's/.*"accessToken":"([^"]+)".*/\1/')

# 5. Simular pagamento aprovado (substitua {paymentId}; exige ADMIN)
curl -s -X POST http://localhost:8080/api/payments/{paymentId}/simulate \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d '{"outcome":"PAID"}'

# 6. Histórico filtrado (exige ADMIN)
curl -s 'http://localhost:8080/api/payments?status=PAID' \
  -H "Authorization: Bearer $TOKEN"
```

Ou faça tudo pela interface do Swagger UI em **Try it out**: execute `POST /api/auth/login`, copie o `accessToken`, clique em **Authorize** e cole o token para testar as rotas administrativas.

---

## Testes automatizados

### Back-end — 49 testes

```bash
cd backend
./mvnw test
```

- **Unitários (Mockito):**
  - `OrderServiceTest` — cálculo de total a partir do preço do banco, agrupamento de itens duplicados, produto inexistente, estoque insuficiente.
  - `PaymentServiceTest` — criação de transação `PENDING` com dados da gateway, reaproveitamento de `PENDING`, bloqueio de pedido já pago, retry após falha, regras de simulação.
  - `WebhookServiceTest` — transições para `PAID`/`FAILED`/`CANCELED`, idempotência por `eventId`, não sobrescrita de status final, `externalId` desconhecido.
  - `SimulatedPaymentGatewayServiceTest` — geração de cobrança, validação de assinatura HMAC (com e sem prefixo `sha256=`), assinatura inválida, status desconhecido, evento sintético de simulação.
  - `JuntosSeFazPaymentGatewayServiceTest` — validação de token/URL no startup, criação de cobrança com Bearer token e payload esperado, mapeamento de respostas e erros HTTP (`401`/`503`/`422`), simulação via `approve`/`decline`/`cancel`, normalização de status e webhook assinado.
- **Integração (`@SpringBootTest` + MockMvc + H2 em modo PostgreSQL):**
  - `OrderPaymentFlowTest` — catálogo e filtros, validação/erros (`400`, `404`, `422`), criação de pedido, fluxo completo pedido → Pix → simulação `PAID` → pedido `PAID` → bloqueio de novo pagamento, webhook assinado + duplicado idempotente, histórico filtrado/paginado, falha + retry + cancelamento.
  - `JuntosSeFazGatewayContextTest` — ativação condicional do adaptador Juntos Se Faz quando `PAYMENT_GATEWAY_MODE=juntossefaz`.
  - `JuntosSeFazFlowTest` — fluxo completo em modo `juntossefaz` contra um servidor HTTP local que replica o contrato de staging: criação de cobrança com Bearer token e simulação `PAID`/`FAILED`/`CANCELED` via ações da gateway, refletidas em `PaymentTransaction`, `Order` e `WebhookService`.
  - `AuthFlowTest` — login com emissão de JWT, `/api/auth/me`, rejeição de credenciais inválidas (`401`) e campos vazios (`422`), proteção de `GET /api/payments` e `POST /api/payments/{id}/simulate` sem token/token inválido (`401 UNAUTHORIZED` em RFC 7807), acesso público ao catálogo e endpoints públicos do Swagger UI (`/api/docs`, `/api/docs-json` e `/api/docs-json/swagger-config`).
  - `CorsFlowTest` — preflight (`OPTIONS`) permitido para `localhost` e para os domínios/aliases da Vercel cobertos pelo padrão `https://cafe-aurora-*.vercel.app`, rejeição de origem desconhecida (`403`) e POST autenticado de simulação com origem de alias da Vercel recebendo `Access-Control-Allow-Origin` correto.

### Front-end — 23 testes

```bash
cd frontend
npm test
```

- `CheckoutPage.test.tsx` — validação do formulário sem chamar a API, fluxo de sucesso criando pedido + iniciando Pix + navegação, exibição de erro da API mantendo o carrinho.
- `LoginPage.test.tsx` — redirecionamento de rota protegida para o login, validação de campos, exibição de credenciais inválidas (`401`) e login com token salvo em `sessionStorage` + retorno à rota solicitada.
- `api.test.ts` — montagem de query params, mapeamento de `ProblemDetail` para `ApiError` com `fieldErrors`, erro de rede, payload de simulação e envio do header `Authorization` somente nas rotas administrativas.
- `checkout.test.ts` — schema Zod e construção do payload do pedido.
- `format.test.ts`, `StatusBadge.test.tsx` — formatação BRL/data e labels/estados visuais.

### Build de verificação

```bash
cd backend && ./mvnw -DskipTests package
cd frontend && npm run build
```

---

## Logs estruturados e tratamento de erros

- **Logs JSON** em produção/dev via `logback-spring.xml` (`LoggingEventCompositeJsonEncoder`): campos `@timestamp`, `level`, `logger_name`, `thread_name`, `message`, `stack_trace` e `service`, além do `requestId` (MDC).
- **`RequestIdFilter`** aceita ou gera `X-Request-Id`, devolve o header na resposta e registra `HTTP MÉTODO /rota -> status (ms)`. Em perfil `test` os logs usam formato legível.
- **Erros padronizados (RFC 7807):**

| Status | Código | Quando |
| --- | --- | --- |
| `400` | `BAD_REQUEST` | JSON malformado, tipo inválido em path/query, parâmetro obrigatório ausente |
| `400` | `INVALID_WEBHOOK` | Assinatura HMAC inválida ou payload de webhook malformado |
| `401` | `UNAUTHORIZED` | Login inválido ou token ausente/inválido/expirado em rota protegida |
| `403` | `FORBIDDEN` | Token válido sem o perfil exigido (ex.: `ADMIN`) |
| `404` | `RESOURCE_NOT_FOUND` | Produto, pedido, transação ou `externalId` inexistente |
| `422` | `VALIDATION_ERROR` | Bean Validation (com mapa `errors` por campo) |
| `422` | `INSUFFICIENT_STOCK` | Estoque insuficiente no pedido |
| `422` | `ORDER_ALREADY_PAID` | Tentativa de pagar pedido já pago |
| `422` | `PAYMENT_NOT_PENDING` / `INVALID_SIMULATION_OUTCOME` / `SIMULATION_NOT_AVAILABLE` | Regras de transição/simulação |
| `500` | `PAYMENT_GATEWAY_ERROR` | Falha de comunicação com o gateway |
| `500` | `INTERNAL_SERVER_ERROR` | Erro inesperado (stack trace apenas no log do servidor) |

---

## Decisões de projeto

- **Preço e total no servidor:** o payload do pedido envia apenas `productId` e `quantity`; preços vêm do banco, evitando manipulação no cliente.
- **Snapshot do item:** `order_items` guarda nome e preço unitário no momento da compra para preservar histórico.
- **Idempotência simples e robusta:** checagem por `eventId` + `UNIQUE` no banco; transições só ocorrem a partir de `PENDING`.
- **Simulação isolada:** o botão de sandbox existe apenas quando `sandbox=true` (modos `simulated` ou `juntossefaz`) e passa pelo mesmo `WebhookService`; no modo `juntossefaz`, aciona primeiro a ação correspondente na gateway de staging.
- **Fallback simulado:** `simulated` continua sendo o padrão do projeto para rodar sem credenciais; `juntossefaz` é ativado explicitamente por `PAYMENT_GATEWAY_MODE=juntossefaz` + `JUNTOSSEFAZ_TOKEN`.
- **Reaproveitamento de PENDING:** evita múltiplos QR Codes acidentais para o mesmo pedido em duplo clique/refresh.
- **Autenticação simples e stateless:** JWT HS256 emitido pelo próprio backend (Spring Security + OAuth2 Resource Server), sem sessão em servidor, com credenciais administrativas por variável de ambiente, comparação em tempo constante e token no `sessionStorage`. O fluxo de compra permanece público para não atritar a experiência do cliente; o histórico e a simulação ficam restritos ao administrador.
- **Monorepo pragmático:** sem complexidade de workspaces no front-end; pastas `backend/` e `frontend/` independentes com Dockerfiles próprios.
- **H2 nos testes de integração:** testes rápidos e sem dependência de Docker; a compatibilidade real com PostgreSQL 17 + Flyway + `ddl-auto=validate` foi verificada manualmente (ver abaixo).

---

## Transparência sobre uso de IA

Conforme requisito do edital, esta seção detalha o uso de IA no desenvolvimento:

- **Ferramentas utilizadas:** agente de código OpenCode com modelo de linguagem (DeepSeek V4.1 Flash) durante toda a estruturação do repositório, geração de boilerplate, implementação inicial, criação de testes e redação desta documentação. O escopo, a stack (Java + Spring Boot no back-end, React no front-end) e a escolha do domínio foram definidos em conjunto com o autor do repositório antes do início do código.
- **O que foi gerado com apoio de IA:** estrutura do monorepo, entidades/migrações Flyway, controllers/services/repositories, camada de gateway simulada e adaptador Juntos Se Faz (substituindo o esqueleto inicial de Pagsmile), configuração de OpenAPI e logs, componentes React/Tailwind, testes automatizados e README.
- **Como o código foi revisado e validado manualmente:**
  - Cada etapa foi compilada e commitada separadamente com Conventional Commits (`chore`, `feat`, `fix`, `docs`, `test`), no total de 32 commits incrementais.
  - **Back-end:** `./mvnw test` executado com sucesso — **49 testes** (unitários + integração), incluindo o adaptador Juntos Se Faz, o fluxo completo em modo `juntossefaz` com servidor HTTP local, os testes de autenticação/autorização JWT e endpoints do Swagger (`AuthFlowTest`) e os testes de CORS para origens locais e aliases da Vercel (`CorsFlowTest`). Adicionalmente, a API foi empacotada e executada de verdade contra um **PostgreSQL 17** local com Flyway aplicando as migrações e Hibernate com `ddl-auto=validate`; o fluxo completo foi exercitado via HTTP (catálogo com filtros, criação de pedido, cobrança Pix, simulação `PAID`, histórico, webhook assinado com HMAC e reenvio idempotente, respostas `404`/`422`, OpenAPI JSON e Swagger UI). A migração de gateway não alterou schema nem migrações.
  - **Bug encontrado e corrigido nessa validação real:** a query de busca de produtos usava parâmetro opcional nulo que o PostgreSQL tipava como `bytea` (`lower(bytea)` não existe). A query foi ajustada com `cast(... as string)` no JPQL (commit `fix(backend)`).
  - **Front-end:** `npm test` (**23 testes**), `npm run build` (TypeScript + Vite) e `npm run lint` (oxlint, apenas avisos não bloqueantes de Fast Refresh em contexts) executados com sucesso.
  - **Docker:** `docker compose config` validou a sintaxe e a interpolação do arquivo; a subida completa dos três containers via Compose **não foi executada localmente** porque o daemon Docker não estava disponível/ativo. Em compensação, os dois Dockerfiles (back-end Java e front-end Nginx) foram construídos e executados com sucesso na **Vercel Container Runtime** durante o deploy real, incluindo o healthcheck do backend (`/actuator/health`) e o build multi-stage do front-end.
  - **Deploy em produção (Vercel + Neon):** projeto criado e vinculado via CLI autenticada, PostgreSQL Neon gratuito provisionado pelo Marketplace, variáveis de produção cadastradas (segredos armazenados como *Sensitive*) e rewrite de SPA/API em `vercel.json`. No primeiro deploy o container do front-end falhou ao iniciar porque o Nginx tentava resolver o upstream `backend` em tempo de inicialização (nome que só existe no Docker Compose); o erro foi diagnosticado pelos logs do runtime e corrigido com resolução dinâmica via `resolver`/variável. Também foi corrigido um `403 Invalid CORS request` ao simular pagamentos por aliases alternativos da Vercel (URLs de deployment/preview): o CORS passou a aceitar padrões de origem (`allowedOriginPatterns`) com `https://cafe-aurora-*.vercel.app`, coberto por `CorsFlowTest`, e a variável de produção foi atualizada. O endpoint público `/api/docs-json/swagger-config` (usado pelo Swagger UI para carregar a configuração) estava sendo bloqueado pelo Spring Security e passou a ser permitido, com cobertura em `AuthFlowTest`. Após a correção, o fluxo completo foi validado por HTTPS em produção: SPA e rotas profundas (`/login`, `/transacoes`), catálogo, criação de pedido (`201`), cobrança Pix real no staging Juntos Se Faz (`201`), login JWT (`200`), histórico protegido (`401` sem token / `200` com token), simulação `PAID` (`200`), transação e pedido `PAID`, health check e OpenAPI.
  - **Juntos Se Faz (staging):** o adaptador foi implementado conforme a documentação oficial de staging e validado com testes automatizados usando um servidor HTTP local que replica o contrato (`POST /payments` e ações `approve`/`decline`/`cancel`). Também foi validado ao vivo contra o staging real com o token pessoal configurado apenas em variáveis de ambiente (nunca versionado), localmente e em produção: criação de cobrança retornou `201` e a simulação administrativa refletiu `PAID` no pedido. O modo `simulated` permanece como padrão sem credenciais.
- **Responsabilidade:** o uso de IA foi tratado como apoio de produtividade; o autor do repositório é responsável por revisar, ajustar e validar o código antes de submeter o desafio.

---

## Histórico de commits

O histórico foi construído de forma incremental e atômica, com Conventional Commits:

1. `chore: initialize monorepo with gitignore and env examples`
2. `chore(backend): scaffold Spring Boot project with Maven wrapper and base config`
3. `feat(backend): add domain entities, Flyway migrations and repositories`
4. `feat(backend): implement products catalog API`
5. `feat(backend): implement order creation and lookup with validation and error handling`
6. `feat(backend): add payment gateway abstraction with simulated and Pagsmile providers`
7. `feat(backend): implement payment processing, webhook idempotency and polling endpoints`
8. `docs(backend): configure OpenAPI/Swagger documentation with examples`
9. `feat(backend): add structured JSON logging, request correlation and CORS config`
10. `test(backend): cover order creation, payment flow, webhook idempotency and gateway`
11. `chore(frontend): scaffold React Vite TypeScript Tailwind app`
12. `feat(frontend): build product catalog, cart drawer and responsive layout`
13. `feat(frontend): implement validated checkout flow with order creation and Pix initiation`
14. `feat(frontend): add Pix payment screen with QR code, polling and sandbox simulation`
15. `test(frontend): add tests for checkout flow, API client and UI helpers`
16. `chore(docker): add multi-stage Dockerfiles and docker-compose for full stack`
17. `fix(backend): cast optional product search filters for PostgreSQL compatibility`
18. `docs: write complete README with architecture, setup, gateway flow and AI transparency`
19. `feat(backend): migrate payment gateway from Pagsmile to Juntos Se Faz`
20. `test(backend): cover Juntos Se Faz charge, webhook and staging simulation flow`
21. `chore: update environment examples and compose for Juntos Se Faz`
22. `docs: update README for Juntos Se Faz gateway migration`
23. `fix(backend): allow 127.0.0.1 origins in CORS configuration`
24. `feat(backend): add JWT admin authentication and protect admin endpoints`
25. `feat(frontend): add admin login flow and protect transaction history`
26. `chore: configure auth env vars and document admin authentication`
27. `chore(deploy): add Vercel Services container configuration`
28. `fix(deploy): resolve backend host dynamically in frontend nginx`
29. `fix(backend): use relative server URL in OpenAPI spec`
30. `docs: document Vercel production deployment`
31. `fix(backend): allow Vercel deployment origins via CORS patterns`
32. `fix(backend): expose Swagger UI configuration endpoint publicly`

> A página de histórico de transações (`/transacoes`) foi entregue junto do commit da tela de pagamento por compartilhar o mesmo fluxo de polling/status.
