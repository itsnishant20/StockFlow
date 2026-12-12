package com.stockflow.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class PurchaseOrderDtos {
    private PurchaseOrderDtos() {}

    public record ItemRequest(@NotNull Long productId,
                              @NotNull @Min(1) Integer quantityOrdered,
                              @NotNull @DecimalMin("0.0") BigDecimal unitCost) {}

    public record PORequest(@NotNull Long supplierId,
                            @NotNull Long warehouseId,
                            Instant expectedDate,
                            @Size(max = 500) String notes,
                            @Valid @NotNull @Size(min = 1) List<ItemRequest> items) {}

    public record ReceiveRequest(@NotNull @Min(1) Integer quantityReceived, String note) {}

    public record ItemResponse(Long id, Long productId, String productName, String sku,
                               int quantityOrdered, int quantityReceived, BigDecimal unitCost,
                               BigDecimal lineTotal) {}

    public record POResponse(Long id, String poNumber, Long supplierId, String supplierName,
                             Long warehouseId, String warehouseCode, String status,
                             Instant orderDate, Instant expectedDate, String notes,
                             String createdBy, Instant createdAt, List<ItemResponse> items) {}
}
