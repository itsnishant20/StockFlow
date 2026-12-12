package com.stockflow.service;

import com.stockflow.entity.*;
import com.stockflow.exception.InsufficientStockException;
import com.stockflow.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {

    @Mock InventoryRepository inventoryRepository;
    @Mock ProductRepository productRepository;
    @Mock WarehouseRepository warehouseRepository;
    @Mock StockMovementRepository movementRepository;
    @Mock UserRepository userRepository;
    @Mock AuditService auditService;

    @InjectMocks InventoryService inventoryService;

    private Product product;
    private Warehouse warehouse;
    private Inventory inventory;
    private User user;

    @BeforeEach
    void setUp() {
        product = Product.builder().id(1L).sku("SKU-1").name("Widget").build();
        warehouse = Warehouse.builder().id(2L).code("WH1").name("Warehouse 1").build();
        inventory = Inventory.builder()
                .id(10L).product(product).warehouse(warehouse)
                .physicalQty(100).reservedQty(20).build();
        user = User.builder().id(1L).username("admin").build();
    }

    @Test
    void reserveSuccessDecreasesAvailable() {
        when(inventoryRepository.findForUpdate(1L, 2L)).thenReturn(Optional.of(inventory));
        when(inventoryRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(movementRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        inventoryService.reserve(1L, 2L, 30, "SALES_ORDER", 5L, "test", user);

        assertEquals(50, inventory.getReservedQty());
        assertEquals(50, inventory.getAvailable());
        verify(movementRepository).save(argThat(m -> m.getType() == MovementType.RESERVATION && m.getQuantity() == 30));
    }

    @Test
    void reserveFailsWhenInsufficientStock() {
        when(inventoryRepository.findForUpdate(1L, 2L)).thenReturn(Optional.of(inventory));

        InsufficientStockException ex = assertThrows(InsufficientStockException.class,
                () -> inventoryService.reserve(1L, 2L, 90, "SALES_ORDER", 5L, "test", user));
        assertTrue(ex.getMessage().contains("Insufficient stock"));
        verify(inventoryRepository, never()).save(any());
    }

    @Test
    void reserveNeverGoesNegativeEvenWithZeroStock() {
        inventory.setPhysicalQty(0);
        inventory.setReservedQty(0);
        when(inventoryRepository.findForUpdate(1L, 2L)).thenReturn(Optional.of(inventory));

        assertThrows(InsufficientStockException.class,
                () -> inventoryService.reserve(1L, 2L, 1, "SALES_ORDER", 5L, "test", user));
    }

    @Test
    void releaseRestoresAvailability() {
        when(inventoryRepository.findForUpdate(1L, 2L)).thenReturn(Optional.of(inventory));
        when(inventoryRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(movementRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        inventoryService.release(1L, 2L, 20, "SALES_ORDER", 5L, "cancel", user);

        assertEquals(0, inventory.getReservedQty());
        assertEquals(100, inventory.getAvailable());
    }

    @Test
    void shipOutDeductsPhysicalAndReserved() {
        inventory.setReservedQty(50);
        when(inventoryRepository.findForUpdate(1L, 2L)).thenReturn(Optional.of(inventory));
        when(inventoryRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(movementRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        inventoryService.shipOut(1L, 2L, 30, "SALES_ORDER", 5L, "ship", user);

        assertEquals(70, inventory.getPhysicalQty());
        assertEquals(20, inventory.getReservedQty());
        assertEquals(50, inventory.getAvailable());
    }

    @Test
    void stockInIncreasesPhysical() {
        inventory.setPhysicalQty(0);
        inventory.setReservedQty(0);
        when(inventoryRepository.findForUpdate(1L, 2L)).thenReturn(Optional.of(inventory));
        when(inventoryRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(movementRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        inventoryService.stockIn(1L, 2L, 50, "PURCHASE_ORDER", 9L, "receipt", user);

        assertEquals(50, inventory.getPhysicalQty());
    }

    @Test
    void adjustRejectsBelowReserved() {
        Inventory inv = Inventory.builder().id(10L).product(product).warehouse(warehouse)
                .physicalQty(100).reservedQty(40).build();
        when(inventoryRepository.findForUpdateById(10L)).thenReturn(Optional.of(inv));

        com.stockflow.dto.InventoryDtos.AdjustRequest req =
                new com.stockflow.dto.InventoryDtos.AdjustRequest(30, "bad");
        assertThrows(com.stockflow.exception.BusinessException.class,
                () -> inventoryService.adjust(10L, req, user));
    }
}
