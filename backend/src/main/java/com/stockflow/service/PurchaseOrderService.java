package com.stockflow.service;

import com.stockflow.dto.PurchaseOrderDtos.ItemResponse;
import com.stockflow.dto.PurchaseOrderDtos.PORequest;
import com.stockflow.dto.PurchaseOrderDtos.POResponse;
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
public class PurchaseOrderService {

    private final PurchaseOrderRepository poRepository;
    private final SupplierRepository supplierRepository;
    private final WarehouseRepository warehouseRepository;
    private final ProductRepository productRepository;
    private final InventoryService inventoryService;
    private final UserRepository userRepository;
    private final AuditService auditService;

    private static final AtomicLong SEQ = new AtomicLong(System.currentTimeMillis() % 100000);

    @Transactional(readOnly = true)
    public Page<POResponse> search(PurchaseOrderStatus status, Long supplierId, String search, Pageable pageable) {
        String s = (search == null || search.isBlank()) ? null : search.trim();
        return poRepository.search(status, supplierId, s, pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public POResponse get(Long id) {
        return toResponse(find(id));
    }

    @Transactional
    public POResponse create(PORequest req) {
        Supplier supplier = supplierRepository.findById(req.supplierId())
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found"));
        Warehouse warehouse = warehouseRepository.findById(req.warehouseId())
                .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found"));

        PurchaseOrder po = PurchaseOrder.builder()
                .poNumber(nextPoNumber())
                .supplier(supplier).warehouse(warehouse)
                .status(PurchaseOrderStatus.DRAFT)
                .expectedDate(req.expectedDate())
                .notes(req.notes())
                .createdBy(SecurityUtils.currentUser(userRepository))
                .build();

        for (var itemReq : req.items()) {
            Product product = productRepository.findById(itemReq.productId())
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + itemReq.productId()));
            po.addItem(PurchaseOrderItem.builder()
                    .product(product)
                    .quantityOrdered(itemReq.quantityOrdered())
                    .quantityReceived(0)
                    .unitCost(itemReq.unitCost())
                    .build());
        }
        PurchaseOrder saved = poRepository.save(po);
        auditService.log("CREATE", "PURCHASE_ORDER", saved.getId(), "Created PO " + saved.getPoNumber());
        return toResponse(saved);
    }

    @Transactional
    public POResponse send(Long id) {
        PurchaseOrder po = find(id);
        if (po.getStatus() != PurchaseOrderStatus.DRAFT) {
            throw new BusinessException("Only DRAFT purchase orders can be sent");
        }
        po.setStatus(PurchaseOrderStatus.SENT);
        PurchaseOrder saved = poRepository.save(po);
        auditService.log("SEND", "PURCHASE_ORDER", id, "Sent PO " + po.getPoNumber());
        return toResponse(saved);
    }

    /** Receives ALL outstanding quantities of every item into the PO warehouse. */
    @Transactional
    public POResponse receive(Long id, String note) {
        PurchaseOrder po = find(id);
        if (po.getStatus() != PurchaseOrderStatus.SENT && po.getStatus() != PurchaseOrderStatus.PARTIALLY_RECEIVED) {
            throw new BusinessException("Only SENT or PARTIALLY_RECEIVED purchase orders can be received");
        }
        User user = SecurityUtils.currentUser(userRepository);
        boolean allReceived = true;
        for (PurchaseOrderItem item : po.getItems()) {
            int outstanding = item.getQuantityOrdered() - item.getQuantityReceived();
            if (outstanding > 0) {
                inventoryService.stockIn(item.getProduct().getId(), po.getWarehouse().getId(),
                        outstanding, "PURCHASE_ORDER", po.getId(),
                        "Receipt for " + po.getPoNumber() + (note != null ? " — " + note : ""), user);
                item.setQuantityReceived(item.getQuantityReceived() + outstanding);
            }
            if (item.getQuantityReceived() < item.getQuantityOrdered()) allReceived = false;
        }
        po.setStatus(allReceived ? PurchaseOrderStatus.RECEIVED : PurchaseOrderStatus.PARTIALLY_RECEIVED);
        PurchaseOrder saved = poRepository.save(po);
        auditService.log("RECEIVE", "PURCHASE_ORDER", id,
                "Received PO " + po.getPoNumber() + " -> " + saved.getStatus());
        return toResponse(saved);
    }

    @Transactional
    public POResponse cancel(Long id) {
        PurchaseOrder po = find(id);
        if (po.getStatus() == PurchaseOrderStatus.RECEIVED || po.getStatus() == PurchaseOrderStatus.CANCELLED) {
            throw new BusinessException("Cannot cancel a " + po.getStatus() + " purchase order");
        }
        po.setStatus(PurchaseOrderStatus.CANCELLED);
        PurchaseOrder saved = poRepository.save(po);
        auditService.log("CANCEL", "PURCHASE_ORDER", id, "Cancelled PO " + po.getPoNumber());
        return toResponse(saved);
    }

    private String nextPoNumber() {
        return "PO-" + Instant.now().toEpochMilli() + "-" + SEQ.incrementAndGet() % 1000;
    }

    private PurchaseOrder find(Long id) {
        return poRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found: " + id));
    }

    private POResponse toResponse(PurchaseOrder po) {
        List<ItemResponse> items = po.getItems().stream().map(i -> new ItemResponse(
                i.getId(), i.getProduct().getId(), i.getProduct().getName(), i.getProduct().getSku(),
                i.getQuantityOrdered(), i.getQuantityReceived(), i.getUnitCost(),
                i.getUnitCost().multiply(java.math.BigDecimal.valueOf(i.getQuantityOrdered()))
        )).toList();
        return new POResponse(po.getId(), po.getPoNumber(), po.getSupplier().getId(), po.getSupplier().getName(),
                po.getWarehouse().getId(), po.getWarehouse().getCode(), po.getStatus().name(),
                po.getOrderDate(), po.getExpectedDate(), po.getNotes(),
                po.getCreatedBy() != null ? po.getCreatedBy().getUsername() : null,
                po.getCreatedAt(), items);
    }
}
