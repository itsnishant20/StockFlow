package com.stockflow.service;

import com.stockflow.dto.InventoryDtos.AdjustRequest;
import com.stockflow.dto.InventoryDtos.InventoryResponse;
import com.stockflow.dto.InventoryDtos.TransferRequest;
import com.stockflow.dto.MovementDtos.MovementResponse;
import com.stockflow.entity.*;
import com.stockflow.exception.BusinessException;
import com.stockflow.exception.InsufficientStockException;
import com.stockflow.exception.ResourceNotFoundException;
import com.stockflow.repository.InventoryRepository;
import com.stockflow.repository.ProductRepository;
import com.stockflow.repository.StockMovementRepository;
import com.stockflow.repository.UserRepository;
import com.stockflow.repository.WarehouseRepository;
import com.stockflow.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class InventoryService {

    private final InventoryRepository inventoryRepository;
    private final ProductRepository productRepository;
    private final WarehouseRepository warehouseRepository;
    private final StockMovementRepository movementRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    // ---------- queries ----------

    @Transactional(readOnly = true)
    public Page<InventoryResponse> list(Pageable pageable) {
        return inventoryRepository.findAll(pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public List<InventoryResponse> byProduct(Long productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        return inventoryRepository.findByProduct(product).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<InventoryResponse> byWarehouse(Long warehouseId) {
        Warehouse warehouse = warehouseRepository.findById(warehouseId)
                .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found"));
        return inventoryRepository.findByWarehouse(warehouse).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<InventoryResponse> lowStock() {
        return inventoryRepository.findBelowAvailable(Integer.MAX_VALUE).stream()
                .filter(i -> i.getProduct().isActive() && i.getAvailable() <= i.getProduct().getReorderLevel())
                .map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public Page<MovementResponse> movements(Pageable pageable) {
        return movementRepository.findAllByOrderByCreatedAtDesc(pageable).map(this::toMovementResponse);
    }

    // ---------- stock primitives (all row-locked) ----------

    /** Locks the inventory row and returns it, creating an empty row if needed. */
    private Inventory lockInventory(Long productId, Long warehouseId) {
        return inventoryRepository.findForUpdate(productId, warehouseId)
                .orElseGet(() -> {
                    Product p = productRepository.findById(productId)
                            .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
                    Warehouse w = warehouseRepository.findById(warehouseId)
                            .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found: " + warehouseId));
                    Inventory created = Inventory.builder()
                            .product(p).warehouse(w).physicalQty(0).reservedQty(0).build();
                    try {
                        return inventoryRepository.saveAndFlush(created);
                    } catch (Exception e) {
                        // concurrent insert race -> re-read under lock
                        return inventoryRepository.findForUpdate(productId, warehouseId)
                                .orElseThrow(() -> new BusinessException("Could not initialise inventory"));
                    }
                });
    }

    private void recordMovement(Product p, Warehouse w, MovementType type, int qty,
                                String refType, Long refId, String note, User user) {
        movementRepository.save(StockMovement.builder()
                .product(p).warehouse(w).type(type).quantity(qty)
                .referenceType(refType).referenceId(refId).note(note).createdBy(user).build());
    }

    /** Reserve stock for an order. Throws InsufficientStockException — never oversells. */
    @Transactional
    public void reserve(Long productId, Long warehouseId, int quantity,
                        String refType, Long refId, String note, User user) {
        if (quantity <= 0) throw new BusinessException("Quantity must be positive");
        Inventory inv = lockInventory(productId, warehouseId);
        if (inv.getAvailable() < quantity) {
            throw new InsufficientStockException(String.format(
                    "Insufficient stock for product %s in warehouse %s: requested %d, available %d",
                    inv.getProduct().getSku(), inv.getWarehouse().getCode(), quantity, inv.getAvailable()));
        }
        inv.setReservedQty(inv.getReservedQty() + quantity);
        inventoryRepository.save(inv);
        recordMovement(inv.getProduct(), inv.getWarehouse(), MovementType.RESERVATION, quantity,
                refType, refId, note, user);
    }

    /** Release previously reserved stock (cancel / rollback). */
    @Transactional
    public void release(Long productId, Long warehouseId, int quantity,
                        String refType, Long refId, String note, User user) {
        Inventory inv = lockInventory(productId, warehouseId);
        int newReserved = Math.max(0, inv.getReservedQty() - quantity);
        int released = inv.getReservedQty() - newReserved;
        inv.setReservedQty(newReserved);
        inventoryRepository.save(inv);
        recordMovement(inv.getProduct(), inv.getWarehouse(), MovementType.RELEASE, released,
                refType, refId, note, user);
    }

    /** Deduct physical + reserved stock on shipment. */
    @Transactional
    public void shipOut(Long productId, Long warehouseId, int quantity,
                        String refType, Long refId, String note, User user) {
        Inventory inv = lockInventory(productId, warehouseId);
        if (inv.getPhysicalQty() < quantity || inv.getReservedQty() < quantity) {
            throw new InsufficientStockException("Cannot ship: stock not reserved or physical qty too low");
        }
        inv.setPhysicalQty(inv.getPhysicalQty() - quantity);
        inv.setReservedQty(inv.getReservedQty() - quantity);
        inventoryRepository.save(inv);
        recordMovement(inv.getProduct(), inv.getWarehouse(), MovementType.OUT, quantity,
                refType, refId, note, user);
    }

    /** Stock-in (purchase receipt, manual). Adds to physical stock. */
    @Transactional
    public void stockIn(Long productId, Long warehouseId, int quantity,
                        String refType, Long refId, String note, User user) {
        if (quantity <= 0) throw new BusinessException("Quantity must be positive");
        Inventory inv = lockInventory(productId, warehouseId);
        inv.setPhysicalQty(inv.getPhysicalQty() + quantity);
        inventoryRepository.save(inv);
        recordMovement(inv.getProduct(), inv.getWarehouse(), MovementType.IN, quantity,
                refType, refId, note, user);
    }

    /** Direct stock adjustment to an absolute physical quantity. */
    @Transactional
    public void adjust(Long inventoryId, AdjustRequest request, User user) {
        user = user != null ? user : SecurityUtils.currentUser(userRepository);
        Inventory inv = inventoryRepository.findForUpdateById(inventoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory row not found"));
        int target = request.newPhysicalQty();
        if (target < inv.getReservedQty()) {
            throw new BusinessException("Physical qty cannot be below reserved qty (" + inv.getReservedQty() + ")");
        }
        int delta = target - inv.getPhysicalQty();
        inv.setPhysicalQty(target);
        inventoryRepository.save(inv);
        recordMovement(inv.getProduct(), inv.getWarehouse(), MovementType.ADJUSTMENT, delta,
                "INVENTORY", inv.getId(), request.note(), user);
    }

    /** Move stock between warehouses (OUT of source, IN to destination). */
    @Transactional
    public void transfer(Long inventoryId, TransferRequest request, User user) {
        user = user != null ? user : SecurityUtils.currentUser(userRepository);
        Inventory source = inventoryRepository.findForUpdateById(inventoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory row not found"));
        Warehouse dest = warehouseRepository.findById(request.toWarehouseId())
                .orElseThrow(() -> new ResourceNotFoundException("Destination warehouse not found"));
        if (dest.getId().equals(source.getWarehouse().getId())) {
            throw new BusinessException("Source and destination warehouses are the same");
        }
        int qty = request.quantity();
        if (source.getAvailable() < qty) {
            throw new InsufficientStockException("Insufficient available stock for transfer");
        }
        // deduct from source
        source.setPhysicalQty(source.getPhysicalQty() - qty);
        inventoryRepository.save(source);
        recordMovement(source.getProduct(), source.getWarehouse(), MovementType.OUT, qty,
                "TRANSFER", null, "Transfer to " + dest.getCode() + ": " + request.note(), user);
        // add to destination
        Inventory destInv = lockInventory(source.getProduct().getId(), dest.getId());
        destInv.setPhysicalQty(destInv.getPhysicalQty() + qty);
        inventoryRepository.save(destInv);
        recordMovement(destInv.getProduct(), destInv.getWarehouse(), MovementType.IN, qty,
                "TRANSFER", null, "Transfer from " + source.getWarehouse().getCode() + ": " + request.note(), user);
        auditService.log("TRANSFER", "INVENTORY", source.getId(),
                qty + " units of product " + source.getProduct().getSku() +
                " from warehouse " + source.getWarehouse().getCode() + " to " + dest.getCode());
    }

    // ---------- mappers ----------

    private InventoryResponse toResponse(Inventory i) {
        return new InventoryResponse(i.getId(), i.getProduct().getId(), i.getProduct().getSku(),
                i.getProduct().getName(), i.getWarehouse().getId(), i.getWarehouse().getCode(),
                i.getPhysicalQty(), i.getReservedQty(), i.getAvailable());
    }

    private MovementResponse toMovementResponse(StockMovement m) {
        return new MovementResponse(m.getId(), m.getProduct().getId(), m.getProduct().getName(),
                m.getWarehouse().getId(), m.getWarehouse().getCode(), m.getType(), m.getQuantity(),
                m.getReferenceType(), m.getReferenceId(), m.getNote(),
                m.getCreatedBy() != null ? m.getCreatedBy().getUsername() : null, m.getCreatedAt());
    }
}
