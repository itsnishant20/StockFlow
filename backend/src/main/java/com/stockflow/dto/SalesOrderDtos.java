package com.stockflow.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class SalesOrderDtos {
    private SalesOrderDtos() {}

    public record ItemRequest(@NotNull Long productId,
                              @NotNull @Min(1) Integer quantity) {}

    public record OrderRequest(@NotNull Long customerId,
                               @NotNull Long warehouseId,
                               @Size(max = 300) String shippingAddress,
                               @Size(max = 500) String notes,
                               @DecimalMin("0.0") BigDecimal taxRate,
                               @Valid @NotNull @Size(min = 1) List<ItemRequest> items) {}

    public record ItemResponse(Long id, Long productId, String productName, String sku,
                               int quantity, BigDecimal unitPrice, BigDecimal lineTotal) {}

    public record OrderResponse(Long id, String orderNumber, Long customerId, String customerName,
                                Long warehouseId, String warehouseCode, String status,
                                Instant orderDate, BigDecimal subtotal, BigDecimal tax,
                                BigDecimal total, String shippingAddress, String notes,
                                String createdBy, Instant createdAt, List<ItemResponse> items,
                                List<PaymentSummary> payments) {}

    public record PaymentSummary(Long id, String paymentNumber, BigDecimal amount,
                                 String method, String status, String transactionId,
                                 Instant paidAt) {}
}
