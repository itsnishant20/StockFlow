package com.stockflow.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public final class InventoryDtos {
    private InventoryDtos() {}

    public record InventoryResponse(Long id, Long productId, String sku, String productName,
                                    Long warehouseId, String warehouseCode,
                                    int physicalQty, int reservedQty, int availableQty) {}

    public record AdjustRequest(@NotNull @Min(0) Integer newPhysicalQty, String note) {}

    public record TransferRequest(@NotNull Long toWarehouseId,
                                  @NotNull @Min(1) Integer quantity,
                                  String note) {}
}
