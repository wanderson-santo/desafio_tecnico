package com.cafeaurora.controller;

import com.cafeaurora.domain.enums.PaymentStatus;
import com.cafeaurora.dto.PageResponse;
import com.cafeaurora.dto.PaymentResponse;
import com.cafeaurora.dto.PaymentSummaryResponse;
import com.cafeaurora.dto.SimulatePaymentRequest;
import com.cafeaurora.dto.WebhookResponse;
import com.cafeaurora.service.PaymentService;
import com.cafeaurora.service.WebhookService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api")
@Tag(name = "Pagamentos", description = "Pagamento Pix, webhook idempotente, simulação sandbox e histórico de transações")
public class PaymentController {

    private final PaymentService paymentService;
    private final WebhookService webhookService;

    public PaymentController(PaymentService paymentService, WebhookService webhookService) {
        this.paymentService = paymentService;
        this.webhookService = webhookService;
    }

    @Operation(
            summary = "Inicia o pagamento Pix de um pedido",
            description = "Cria uma transação PENDING e solicita a cobrança ao gateway ativo. "
                    + "Se o pedido já possuir uma transação PENDING, ela é retornada (reaproveitamento do QR Code)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Cobrança criada"),
            @ApiResponse(responseCode = "404", description = "Pedido não encontrado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "422", description = "Pedido já pago ou regra de negócio violada",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "500", description = "Falha na comunicação com o gateway",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    @PostMapping("/orders/{orderId}/payments")
    public ResponseEntity<PaymentResponse> initiatePayment(
            @Parameter(description = "Identificador do pedido", example = "1f0c8a9e-2f2a-4a7b-9e0e-4b6a5c2d1e10")
            @PathVariable UUID orderId
    ) {
        PaymentResponse payment = paymentService.initiatePayment(orderId);
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/payments/{id}")
                .buildAndExpand(payment.id())
                .toUri();
        return ResponseEntity.status(HttpStatus.CREATED).location(location).body(payment);
    }

    @Operation(summary = "Consulta uma transação de pagamento",
            description = "Usado pela interface para polling do status até a conclusão do pagamento.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Transação encontrada"),
            @ApiResponse(responseCode = "404", description = "Transação não encontrada",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "500", description = "Erro interno inesperado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    @GetMapping("/payments/{id}")
    public PaymentResponse getPayment(
            @Parameter(description = "Identificador da transação", example = "8d1e7b8a-2f8f-4b6a-9f25-9d1b2c3e4f50")
            @PathVariable UUID id
    ) {
        return paymentService.getById(id);
    }

    @Operation(summary = "Lista transações com filtro por status e paginação",
            description = "Retorna o histórico de transações ordenado da mais recente para a mais antiga. "
                    + "Requer perfil ADMIN (Authorization: Bearer <token>).")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Página de transações"),
            @ApiResponse(responseCode = "400", description = "Parâmetros inválidos (ex.: status desconhecido)",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "403", description = "Token sem permissão de administrador",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "500", description = "Erro interno inesperado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    @GetMapping("/payments")
    public PageResponse<PaymentSummaryResponse> listPayments(
            @Parameter(description = "Filtro por status (PENDING, PAID, FAILED, CANCELED)", example = "PAID")
            @RequestParam(required = false) PaymentStatus status,
            @Parameter(description = "Número da página (base 0)", example = "0")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Itens por página (1 a 100)", example = "10")
            @RequestParam(defaultValue = "10") int size
    ) {
        return paymentService.list(status, page, size);
    }

    @Operation(
            summary = "Recebe webhooks de pagamento",
            description = "Valida a assinatura HMAC-SHA256 do header `X-Signature` com o segredo "
                    + "`PAYMENT_WEBHOOK_SECRET` e processa o evento de forma idempotente pelo `eventId`. "
                    + "Aceita `{\"eventId\":\"...\",\"externalId\":\"...\",\"status\":\"PAID|FAILED|CANCELED\"}` "
                    + "ou status no formato da gateway (`approved`, `declined`, `cancelled`, `expired` etc.)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Evento processado ou já processado anteriormente (duplicate=true)"),
            @ApiResponse(responseCode = "400", description = "Assinatura inválida ou payload malformado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Transação externa não encontrada",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "500", description = "Erro interno inesperado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    @PostMapping(value = "/payments/webhook", consumes = MediaType.ALL_VALUE)
    public WebhookResponse webhook(
            @Parameter(description = "Assinatura HMAC-SHA256 (hexadecimal) do corpo bruto da requisição", example = "sha256=...")
            @RequestHeader(value = "X-Signature", required = false) String signature,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = true,
                    description = "Payload JSON enviado pela gateway",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = String.class),
                            examples = {
                                    @ExampleObject(name = "pagamentoAprovado",
                                            value = "{\"eventId\":\"evt_123\",\"externalId\":\"payments_0123456789abcdef\",\"status\":\"PAID\"}"),
                                    @ExampleObject(name = "pagamentoFalhou",
                                            value = "{\"eventId\":\"evt_124\",\"externalId\":\"payments_0123456789abcdef\",\"status\":\"FAILED\"}")
                            }
                    )
            )
            @RequestBody String rawPayload
    ) {
        return webhookService.processWebhook(rawPayload, signature);
    }

    @Operation(
            summary = "Simula a conclusão de um pagamento (modo sandbox/staging)",
            description = "Disponível com PAYMENT_GATEWAY_MODE=simulated ou juntossefaz. No modo simulated gera um "
                    + "evento local idempotente; no modo juntossefaz aciona o endpoint de ação da gateway "
                    + "(approve, decline ou cancel) e aplica a transição via WebhookService. "
                    + "Requer perfil ADMIN (Authorization: Bearer <token>)."
    )
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Pagamento simulado e status atualizado"),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "403", description = "Token sem permissão de administrador",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Transação não encontrada",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "422", description = "Simulação indisponível, resultado inválido ou pagamento já finalizado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "500", description = "Erro interno inesperado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    @PostMapping("/payments/{id}/simulate")
    public PaymentResponse simulatePayment(
            @Parameter(description = "Identificador da transação", example = "8d1e7b8a-2f8f-4b6a-9f25-9d1b2c3e4f50")
            @PathVariable UUID id,
            @Valid @RequestBody SimulatePaymentRequest request
    ) {
        return paymentService.simulate(id, request);
    }
}
