package com.stockflow.dto;

import com.stockflow.entity.PaymentMethod;
import com.stockflow.entity.PaymentStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;

public final class PaymentDtos {
    private PaymentDtos() {}

    public record PaymentRequest(@NotNull Long salesOrderId,
                                 @NotNull @DecimalMin("0.01") BigDecimal amount,
                                 @NotNull PaymentMethod method) {}

    public record PaymentResponse(Long id, String paymentNumber, Long salesOrderId,
                                  String orderNumber, BigDecimal amount, String method,
                                  String status, String transactionId, String failureReason,
                                  Instant paidAt, String processedBy, Instant createdAt) {}

    public record PaymentSearchRequest(PaymentStatus status, PaymentMethod method, String search) {}
}
