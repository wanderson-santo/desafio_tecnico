package com.cafeaurora.dto;

import com.cafeaurora.domain.Product;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Produto do catálogo de cafés especiais")
public record ProductResponse(
        @Schema(description = "Identificador do produto", example = "1")
        Long id,
        @Schema(description = "Nome do café", example = "Aurora Nascente")
        String name,
        @Schema(description = "Slug único do produto", example = "aurora-nascente")
        String slug,
        @Schema(description = "Descrição completa do café")
        String description,
        @Schema(description = "Origem do café", example = "Yirgacheffe, Etiópia")
        String origin,
        @Schema(description = "Nível de torra", example = "Claro")
        String roast,
        @Schema(description = "Notas sensoriais", example = "Jasmim, bergamota e pêssego branco")
        String notes,
        @Schema(description = "Preço unitário em BRL", example = "54.90")
        BigDecimal price,
        @Schema(description = "URL da imagem do produto")
        String imageUrl,
        @Schema(description = "Estoque disponível", example = "28")
        Integer stock
) {

    public static ProductResponse from(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getSlug(),
                product.getDescription(),
                product.getOrigin(),
                product.getRoast(),
                product.getNotes(),
                product.getPrice(),
                product.getImageUrl(),
                product.getStock()
        );
    }
}
