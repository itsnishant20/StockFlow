package com.stockflow.dto;

import com.stockflow.entity.MovementType;

import java.time.Instant;

public final class MovementDtos {
    private MovementDtos() {}

    public record MovementResponse(Long id, Long productId, String productName,
                                   Long warehouseId, String warehouseCode,
                                   MovementType type, int quantity,
                                   String referenceType, Long referenceId,
                                   String note, String createdBy, Instant createdAt) {}
}
