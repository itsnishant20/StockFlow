package com.stockflow.service;

import com.stockflow.dto.SalesOrderDtos.ItemRequest;
import com.stockflow.dto.SalesOrderDtos.OrderRequest;
import com.stockflow.entity.*;
import com.stockflow.exception.BusinessException;
import com.stockflow.repository.*;
import com.stockflow.security.SecurityUtils;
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
class SalesOrderServiceTest {

    @Mock SalesOrderRepository orderRepository;
    @Mock CustomerRepository customerRepository;
    @Mock WarehouseRepository warehouseRepository;
    @Mock ProductRepository productRepository;
    @Mock InventoryRepository inventoryRepository;
    @Mock PaymentRepository paymentRepository;
    @Mock InventoryService inventoryService;
    @Mock UserRepository userRepository;
    @Mock AuditService auditService;

    @InjectMocks SalesOrderService orderService;

    private Customer customer;
    private Warehouse warehouse;
    private Product product;
    private User user;

    @BeforeEach
    void setUp() {
        customer = Customer.builder().id(1L).code("C1").name("Cust").build();
        warehouse = Warehouse.builder().id(2L).code("WH1").build();
        product = Product.builder().id(3L).sku("SKU").name("Widget")
                .unitPrice(new BigDecimal("10.00")).active(true).build();
        user = User.builder().id(1L).username("admin").build();

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("admin", null, List.of()));
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(user));
    }

    private OrderRequest request(int qty) {
        return new OrderRequest(1L, 2L, null, null, null,
                List.of(new ItemRequest(3L, qty)));
    }

    private void stubCreateDeps() {
        when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));
        when(warehouseRepository.findById(2L)).thenReturn(Optional.of(warehouse));
        when(productRepository.findById(3L)).thenReturn(Optional.of(product));
        when(inventoryRepository.findByProductIdAndWarehouseId(3L, 2L))
                .thenReturn(Optional.of(Inventory.builder()
                        .physicalQty(100).reservedQty(0).build()));
        when(orderRepository.save(any())).thenAnswer(i -> {
            SalesOrder o = i.getArgument(0);
            if (o != null) o.setId(50L);
            return o;
        });
        when(paymentRepository.findBySalesOrderOrderByCreatedAtDesc(any()))
                .thenReturn(List.of());
    }

    @Test
    void createComputesTotalsAndPendingStatus() {
        stubCreateDeps();
        var resp = orderService.create(request(3));
        assertEquals("PENDING", resp.status());
        assertEquals(0, new BigDecimal("30.00").compareTo(resp.subtotal()));
        assertEquals(0, new BigDecimal("30.00").compareTo(resp.total()));
        assertEquals(1, resp.items().size());
    }

    @Test
    void createRejectsWhenStockUnavailable() {
        stubCreateDeps();
        when(inventoryRepository.findByProductIdAndWarehouseId(3L, 2L))
                .thenReturn(Optional.of(Inventory.builder()
                        .physicalQty(2).reservedQty(0).build()));
        assertThrows(BusinessException.class, () -> orderService.create(request(5)));
    }

    @Test
    void confirmReservesStock() {
        stubCreateDeps();
        SalesOrder order = SalesOrder.builder()
                .id(50L).orderNumber("SO-1").customer(customer).warehouse(warehouse)
                .status(OrderStatus.PENDING).build();
        OrderItem item = OrderItem.builder().product(product).quantity(3)
                .unitPrice(BigDecimal.TEN).lineTotal(new BigDecimal("30.00")).build();
        order.setItems(new java.util.ArrayList<>(List.of(item)));
        when(orderRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(order));
        when(orderRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        var resp = orderService.transition(50L, OrderStatus.CONFIRMED);
        assertEquals("CONFIRMED", resp.status());
        verify(inventoryService).reserve(eq(3L), eq(2L), eq(3), eq("SALES_ORDER"),
                eq(50L), anyString(), any());
    }

    @Test
    void invalidTransitionRejected() {
        SalesOrder order = SalesOrder.builder()
                .id(50L).orderNumber("SO-1").customer(customer).warehouse(warehouse)
                .status(OrderStatus.PENDING).build();
        order.setItems(new java.util.ArrayList<>());
        when(orderRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(order));

        assertThrows(BusinessException.class,
                () -> orderService.transition(50L, OrderStatus.DELIVERED));
    }

    @Test
    void shipTransitionDeductsStock() {
        SalesOrder order = SalesOrder.builder()
                .id(50L).orderNumber("SO-1").customer(customer).warehouse(warehouse)
                .status(OrderStatus.PROCESSING).build();
        OrderItem item = OrderItem.builder().product(product).quantity(3)
                .unitPrice(BigDecimal.TEN).lineTotal(new BigDecimal("30.00")).build();
        order.setItems(new java.util.ArrayList<>(List.of(item)));
        when(orderRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(order));
        when(orderRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(paymentRepository.findBySalesOrderOrderByCreatedAtDesc(any())).thenReturn(List.of());

        var resp = orderService.transition(50L, OrderStatus.SHIPPED);
        assertEquals("SHIPPED", resp.status());
        verify(inventoryService).shipOut(eq(3L), eq(2L), eq(3), eq("SALES_ORDER"),
                eq(50L), anyString(), any());
    }

    @Test
    void cancelFromConfirmedReleasesReservation() {
        SalesOrder order = SalesOrder.builder()
                .id(50L).orderNumber("SO-1").customer(customer).warehouse(warehouse)
                .status(OrderStatus.CONFIRMED).build();
        OrderItem item = OrderItem.builder().product(product).quantity(3)
                .unitPrice(BigDecimal.TEN).lineTotal(new BigDecimal("30.00")).build();
        order.setItems(new java.util.ArrayList<>(List.of(item)));
        when(orderRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(order));
        when(orderRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(paymentRepository.findBySalesOrderOrderByCreatedAtDesc(any())).thenReturn(List.of());

        var resp = orderService.transition(50L, OrderStatus.CANCELLED);
        assertEquals("CANCELLED", resp.status());
        verify(inventoryService).release(eq(3L), eq(2L), eq(3), eq("SALES_ORDER"),
                eq(50L), anyString(), any());
    }

    @Test
    void duplicateProcessingImpossibleAfterTerminalState() {
        SalesOrder order = SalesOrder.builder()
                .id(50L).orderNumber("SO-1").customer(customer).warehouse(warehouse)
                .status(OrderStatus.DELIVERED).build();
        order.setItems(new java.util.ArrayList<>());
        when(orderRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(order));
        assertThrows(BusinessException.class,
                () -> orderService.transition(50L, OrderStatus.SHIPPED));
    }
}
