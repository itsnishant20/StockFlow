package com.stockflow.service;

import com.stockflow.dto.PaymentDtos.PaymentRequest;
import com.stockflow.dto.PaymentDtos.PaymentResponse;
import com.stockflow.entity.*;
import com.stockflow.exception.BusinessException;
import com.stockflow.exception.ResourceNotFoundException;
import com.stockflow.repository.*;
import com.stockflow.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final SalesOrderRepository orderRepository;
    private final UserRepository userRepository;
    private final PaymentGateway paymentGateway;
    private final SalesOrderService salesOrderService;
    private final AuditService auditService;

    private static final AtomicLong SEQ = new AtomicLong(System.currentTimeMillis() % 100000);

    @Transactional(readOnly = true)
    public Page<PaymentResponse> search(PaymentStatus status, PaymentMethod method, String search, Pageable pageable) {
        String s = (search == null || search.isBlank()) ? null : search.trim();
        return paymentRepository.search(status, method, s, pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public PaymentResponse get(Long id) {
        return toResponse(find(id));
    }

    /** Processes a simulated payment for a sales order. */
    @Transactional
    public PaymentResponse pay(PaymentRequest req) {
        SalesOrder order = orderRepository.findByIdForUpdate(req.salesOrderId())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + req.salesOrderId()));

        if (order.getStatus() == OrderStatus.CANCELLED || order.getStatus() == OrderStatus.DELIVERED) {
            throw new BusinessException("Cannot pay for an order in status " + order.getStatus());
        }
        if (paymentRepository.countBySalesOrderAndStatus(order, PaymentStatus.COMPLETED) > 0) {
            throw new BusinessException("Order already has a completed payment");
        }
        if (req.amount().compareTo(order.getTotal()) != 0) {
            throw new BusinessException("Payment amount must equal order total (" + order.getTotal() + ")");
        }

        Payment payment = Payment.builder()
                .paymentNumber(nextPaymentNumber())
                .salesOrder(order)
                .amount(req.amount())
                .method(req.method())
                .status(PaymentStatus.PENDING)
                .processedBy(SecurityUtils.currentUser(userRepository))
                .build();
        payment = paymentRepository.save(payment);

        PaymentGateway.GatewayResult result =
                paymentGateway.charge(req.amount(), order.getOrderNumber(), req.method().name());

        if (result.approved()) {
            payment.setStatus(PaymentStatus.COMPLETED);
            payment.setTransactionId(result.transactionId());
            payment.setPaidAt(Instant.now());
            paymentRepository.save(payment);
            // a paid PENDING order is auto-confirmed -> stock gets reserved
            salesOrderService.confirmIfPending(order);
            auditService.log("PAYMENT", "PAYMENT", payment.getId(),
                    "Payment " + payment.getPaymentNumber() + " completed for " + order.getOrderNumber());
        } else {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureReason(result.failureReason());
            paymentRepository.save(payment);
            auditService.log("PAYMENT_FAILED", "PAYMENT", payment.getId(),
                    "Payment " + payment.getPaymentNumber() + " failed: " + result.failureReason());
        }
        return toResponse(payment);
    }

    /** Refunds a completed payment. Marks it REFUNDED; stock is not auto-restocked. */
    @Transactional
    public PaymentResponse refund(Long id) {
        Payment payment = find(id);
        if (payment.getStatus() != PaymentStatus.COMPLETED) {
            throw new BusinessException("Only COMPLETED payments can be refunded");
        }
        payment.setStatus(PaymentStatus.REFUNDED);
        Payment saved = paymentRepository.save(payment);
        auditService.log("REFUND", "PAYMENT", id,
                "Refunded payment " + payment.getPaymentNumber() + " (" + payment.getAmount() + ")");
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> byOrder(Long orderId) {
        SalesOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        return paymentRepository.findBySalesOrderOrderByCreatedAtDesc(order).stream()
                .map(this::toResponse).toList();
    }

    private String nextPaymentNumber() {
        return "PAY-" + Instant.now().toEpochMilli() + "-" + SEQ.incrementAndGet() % 1000;
    }

    private Payment find(Long id) {
        return paymentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + id));
    }

    private PaymentResponse toResponse(Payment p) {
        return new PaymentResponse(p.getId(), p.getPaymentNumber(), p.getSalesOrder().getId(),
                p.getSalesOrder().getOrderNumber(), p.getAmount(), p.getMethod().name(),
                p.getStatus().name(), p.getTransactionId(), p.getFailureReason(),
                p.getPaidAt(), p.getProcessedBy() != null ? p.getProcessedBy().getUsername() : null,
                p.getCreatedAt());
    }
}
