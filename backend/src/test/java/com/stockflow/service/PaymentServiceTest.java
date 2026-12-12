package com.stockflow.service;

import com.stockflow.dto.PaymentDtos.PaymentRequest;
import com.stockflow.entity.*;
import com.stockflow.exception.BusinessException;
import com.stockflow.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PaymentServiceTest {

    @Mock PaymentRepository paymentRepository;
    @Mock SalesOrderRepository orderRepository;
    @Mock UserRepository userRepository;
    @Mock PaymentGateway paymentGateway;
    @Mock SalesOrderService salesOrderService;
    @Mock AuditService auditService;

    @InjectMocks PaymentService paymentService;

    private SalesOrder order;
    private User user;

    @BeforeEach
    void setUp() {
        order = SalesOrder.builder().id(7L).orderNumber("SO-7")
                .customer(Customer.builder().id(1L).name("C").build())
                .warehouse(Warehouse.builder().id(2L).code("W").build())
                .status(OrderStatus.PENDING)
                .total(new BigDecimal("100.00"))
                .subtotal(new BigDecimal("100.00")).tax(BigDecimal.ZERO).build();
        order.setItems(new java.util.ArrayList<>());
        user = User.builder().id(1L).username("admin").build();

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("admin", null, List.of()));
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(user));
        lenient().when(paymentRepository.save(any())).thenAnswer(i -> {
            Payment p = i.getArgument(0);
            if (p.getId() == null) p.setId(99L);
            return p;
        });
    }

    @Test
    void successfulPaymentCompletesAndConfirmsOrder() {
        when(orderRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(order));
        when(paymentRepository.countBySalesOrderAndStatus(order, PaymentStatus.COMPLETED)).thenReturn(0L);
        when(paymentGateway.charge(any(), eq("SO-7"), eq("SIMULATED")))
                .thenReturn(new PaymentGateway.GatewayResult(true, "TXN-1", null));

        var resp = paymentService.pay(new PaymentRequest(7L, new BigDecimal("100.00"), PaymentMethod.SIMULATED));

        assertEquals("COMPLETED", resp.status());
        assertEquals("TXN-1", resp.transactionId());
        verify(salesOrderService).confirmIfPending(order);
    }

    @Test
    void duplicateCompletedPaymentRejected() {
        when(orderRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(order));
        when(paymentRepository.countBySalesOrderAndStatus(order, PaymentStatus.COMPLETED)).thenReturn(1L);

        assertThrows(BusinessException.class,
                () -> paymentService.pay(new PaymentRequest(7L, new BigDecimal("100.00"), PaymentMethod.SIMULATED)));
    }

    @Test
    void amountMismatchRejected() {
        when(orderRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(order));

        assertThrows(BusinessException.class,
                () -> paymentService.pay(new PaymentRequest(7L, new BigDecimal("50.00"), PaymentMethod.CASH)));
    }

    @Test
    void failedGatewayMarksPaymentFailed() {
        when(orderRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(order));
        when(paymentRepository.countBySalesOrderAndStatus(order, PaymentStatus.COMPLETED)).thenReturn(0L);
        when(paymentGateway.charge(any(), any(), any()))
                .thenReturn(new PaymentGateway.GatewayResult(false, null, "card declined"));

        var resp = paymentService.pay(new PaymentRequest(7L, new BigDecimal("100.00"), PaymentMethod.CREDIT_CARD));

        assertEquals("FAILED", resp.status());
        assertEquals("card declined", resp.failureReason());
        verify(salesOrderService, never()).confirmIfPending(any());
    }

    @Test
    void refundOnlyCompleted() {
        Payment p = Payment.builder().id(5L).paymentNumber("PAY-5")
                .salesOrder(order).amount(BigDecimal.TEN)
                .status(PaymentStatus.COMPLETED).build();
        when(paymentRepository.findById(5L)).thenReturn(Optional.of(p));

        var resp = paymentService.refund(5L);
        assertEquals("REFUNDED", resp.status());

        p.setStatus(PaymentStatus.PENDING);
        assertThrows(BusinessException.class, () -> paymentService.refund(5L));
    }
}
