package com.stockflow.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public final class ProductDtos {
    private ProductDtos() {}

    public record ProductRequest(
            @NotBlank @Size(max = 50) String sku,
            @NotBlank @Size(max = 200) String name,
            @Size(max = 1000) String description,
            @NotNull Long categoryId,
            @NotNull @DecimalMin("0.0") BigDecimal unitPrice,
            @DecimalMin("0.0") BigDecimal costPrice,
            Integer reorderLevel,
            @Size(max = 20) String unit,
            Boolean active) {}

    public record ProductResponse(Long id, String sku, String name, String description,
                                  Long categoryId, String categoryName,
                                  BigDecimal unitPrice, BigDecimal costPrice,
                                  int reorderLevel, String unit, boolean active) {}
}
