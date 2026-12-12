package com.stockflow.service;

import com.stockflow.dto.SalesOrderDtos.ItemResponse;
import com.stockflow.dto.SalesOrderDtos.OrderRequest;
import com.stockflow.dto.SalesOrderDtos.OrderResponse;
import com.stockflow.dto.SalesOrderDtos.PaymentSummary;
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

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

@Service
@RequiredArgsConstructor
public class SalesOrderService {

    private final SalesOrderRepository orderRepository;
    private final CustomerRepository customerRepository;
    private final WarehouseRepository warehouseRepository;
    private final ProductRepository productRepository;
    private final InventoryRepository inventoryRepository;
    private final PaymentRepository paymentRepository;
    private final InventoryService inventoryService;
    private final UserRepository userRepository;
    private final AuditService auditService;

    private static final AtomicLong SEQ = new AtomicLong(System.currentTimeMillis() % 100000);
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    @Transactional(readOnly = true)
    public Page<OrderResponse> search(OrderStatus status, Long customerId, String search, Pageable pageable) {
        String s = (search == null || search.isBlank()) ? null : search.trim();
        return orderRepository.search(status, customerId, s, pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public OrderResponse get(Long id) {
        return toResponse(find(id));
    }

    @Transactional(readOnly = true)
    public OrderResponse getByNumber(String orderNumber) {
        return toResponse(orderRepository.findByOrderNumber(orderNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderNumber)));
    }

    /** Creates a PENDING order. Stock is NOT reserved yet — that happens on confirmation. */
    @Transactional
    public OrderResponse create(OrderRequest req) {
        Customer customer = customerRepository.findById(req.customerId())
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));
        Warehouse warehouse = warehouseRepository.findById(req.warehouseId())
                .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found"));

        SalesOrder order = SalesOrder.builder()
                .orderNumber(nextOrderNumber())
                .customer(customer).warehouse(warehouse)
                .status(OrderStatus.PENDING)
                .shippingAddress(req.shippingAddress())
                .notes(req.notes())
                .createdBy(SecurityUtils.currentUser(userRepository))
                .build();

        BigDecimal subtotal = BigDecimal.ZERO;
        for (var itemReq : req.items()) {
            Product product = productRepository.findById(itemReq.productId())
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + itemReq.productId()));
            if (!product.isActive()) {
                throw new BusinessException("Product is inactive: " + product.getSku());
            }
            BigDecimal lineTotal = product.getUnitPrice()
                    .multiply(BigDecimal.valueOf(itemReq.quantity()))
                    .setScale(2, RoundingMode.HALF_UP);
            subtotal = subtotal.add(lineTotal);
            order.addItem(OrderItem.builder()
                    .product(product)
                    .quantity(itemReq.quantity())
                    .unitPrice(product.getUnitPrice())
                    .lineTotal(lineTotal)
                    .build());
        }

        order.setSubtotal(subtotal.setScale(2, RoundingMode.HALF_UP));
        BigDecimal rate = req.taxRate() != null ? req.taxRate() : BigDecimal.ZERO;
        order.setTax(order.getSubtotal().multiply(rate)
                .divide(HUNDRED, 2, RoundingMode.HALF_UP));
        order.setTotal(order.getSubtotal().add(order.getTax()));

        // early availability check (non-locking); authoritative check happens at confirmation
        for (OrderItem item : order.getItems()) {
            int available = inventoryRepository
                    .findByProductIdAndWarehouseId(item.getProduct().getId(), warehouse.getId())
                    .map(Inventory::getAvailable).orElse(0);
            if (available < item.getQuantity()) {
                throw new BusinessException(String.format(
                        "Insufficient stock for %s: requested %d, available %d",
                        item.getProduct().getSku(), item.getQuantity(), available));
            }
        }

        SalesOrder saved = orderRepository.save(order);
        auditService.log("CREATE", "SALES_ORDER", saved.getId(), "Created order " + saved.getOrderNumber());
        return toResponse(saved);
    }

    /** Applies a lifecycle transition with all inventory side-effects, under a row lock. */
    @Transactional
    public OrderResponse transition(Long id, OrderStatus target) {
        SalesOrder order = orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + id));
        if (order.getStatus() == target) {
            throw new BusinessException("Order is already " + target);
        }
        if (!order.canTransitionTo(target)) {
            throw new BusinessException("Cannot transition order from " + order.getStatus() + " to " + target);
        }

        User user = SecurityUtils.currentUser(userRepository);
        OrderStatus from = order.getStatus();

        switch (target) {
            case CONFIRMED -> {
                for (OrderItem item : order.getItems()) {
                    inventoryService.reserve(item.getProduct().getId(), order.getWarehouse().getId(),
                            item.getQuantity(), "SALES_ORDER", order.getId(),
                            "Reserve for " + order.getOrderNumber(), user);
                }
            }
            case SHIPPED -> {
                for (OrderItem item : order.getItems()) {
                    inventoryService.shipOut(item.getProduct().getId(), order.getWarehouse().getId(),
                            item.getQuantity(), "SALES_ORDER", order.getId(),
                            "Shipment for " + order.getOrderNumber(), user);
                }
            }
            case CANCELLED -> {
                if (from == OrderStatus.CONFIRMED || from == OrderStatus.PROCESSING) {
                    for (OrderItem item : order.getItems()) {
                        inventoryService.release(item.getProduct().getId(), order.getWarehouse().getId(),
                                item.getQuantity(), "SALES_ORDER", order.getId(),
                                "Cancel release for " + order.getOrderNumber(), user);
                    }
                }
            }
            default -> { }
        }

        order.setStatus(target);
        SalesOrder saved = orderRepository.save(order);
        auditService.log("STATUS_CHANGE", "SALES_ORDER", id,
                order.getOrderNumber() + ": " + from + " -> " + target);
        return toResponse(saved);
    }

    /** Called by PaymentService after a successful payment when the order is still PENDING. */
    @Transactional
    public void confirmIfPending(SalesOrder order) {
        if (order.getStatus() == OrderStatus.PENDING) {
            transition(order.getId(), OrderStatus.CONFIRMED);
        }
    }

    private String nextOrderNumber() {
        return "SO-" + Instant.now().toEpochMilli() + "-" + SEQ.incrementAndGet() % 1000;
    }

    public SalesOrder findEntity(Long id) {
        return find(id);
    }

    private SalesOrder find(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + id));
    }

    private OrderResponse toResponse(SalesOrder o) {
        List<ItemResponse> items = o.getItems().stream().map(i -> new ItemResponse(
                i.getId(), i.getProduct().getId(), i.getProduct().getName(), i.getProduct().getSku(),
                i.getQuantity(), i.getUnitPrice(), i.getLineTotal())).toList();
        List<PaymentSummary> payments = paymentRepository
                .findBySalesOrderOrderByCreatedAtDesc(o).stream()
                .map(p -> new PaymentSummary(p.getId(), p.getPaymentNumber(), p.getAmount(),
                        p.getMethod().name(), p.getStatus().name(), p.getTransactionId(), p.getPaidAt()))
                .toList();
        return new OrderResponse(o.getId(), o.getOrderNumber(), o.getCustomer().getId(), o.getCustomer().getName(),
                o.getWarehouse().getId(), o.getWarehouse().getCode(), o.getStatus().name(),
                o.getOrderDate(), o.getSubtotal(), o.getTax(), o.getTotal(),
                o.getShippingAddress(), o.getNotes(),
                o.getCreatedBy() != null ? o.getCreatedBy().getUsername() : null,
                o.getCreatedAt(), items, payments);
    }
}
