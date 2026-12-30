package com.cafeaurora.controller;

import com.cafeaurora.dto.ProductResponse;
import com.cafeaurora.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/products")
@Tag(name = "Produtos", description = "Catálogo de cafés especiais")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @Operation(
            summary = "Lista os cafés disponíveis",
            description = "Retorna os produtos ativos, com busca opcional por nome/origem/notas e filtro por torra."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista de produtos retornada com sucesso"),
            @ApiResponse(responseCode = "500", description = "Erro interno inesperado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    @GetMapping
    public List<ProductResponse> list(
            @Parameter(description = "Busca textual por nome, origem ou notas sensoriais", example = "Etiópia")
            @RequestParam(required = false) String search,
            @Parameter(description = "Filtro por nível de torra", example = "Claro")
            @RequestParam(required = false) String roast
    ) {
        return productService.list(search, roast);
    }

    @Operation(summary = "Busca um café pelo identificador")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Produto encontrado"),
            @ApiResponse(responseCode = "404", description = "Produto não encontrado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "500", description = "Erro interno inesperado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    @GetMapping("/{id}")
    public ProductResponse getById(
            @Parameter(description = "Identificador do produto", example = "1")
            @PathVariable Long id
    ) {
        return productService.getById(id);
    }
}
