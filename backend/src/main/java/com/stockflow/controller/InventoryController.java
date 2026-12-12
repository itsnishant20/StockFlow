package com.stockflow.controller;

import com.stockflow.dto.InventoryDtos.AdjustRequest;
import com.stockflow.dto.InventoryDtos.InventoryResponse;
import com.stockflow.dto.InventoryDtos.TransferRequest;
import com.stockflow.dto.MovementDtos.MovementResponse;
import com.stockflow.service.InventoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/inventory")
@RequiredArgsConstructor
public class InventoryController {

    private final InventoryService inventoryService;

    @GetMapping
    public ResponseEntity<Page<InventoryResponse>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(inventoryService.list(
                PageRequest.of(page, Math.min(size, 100), Sort.by("id"))));
    }

    @GetMapping("/product/{productId}")
    public ResponseEntity<List<InventoryResponse>> byProduct(@PathVariable Long productId) {
        return ResponseEntity.ok(inventoryService.byProduct(productId));
    }

    @GetMapping("/warehouse/{warehouseId}")
    public ResponseEntity<List<InventoryResponse>> byWarehouse(@PathVariable Long warehouseId) {
        return ResponseEntity.ok(inventoryService.byWarehouse(warehouseId));
    }

    @GetMapping("/low-stock")
    public ResponseEntity<List<InventoryResponse>> lowStock() {
        return ResponseEntity.ok(inventoryService.lowStock());
    }

    @GetMapping("/movements")
    public ResponseEntity<Page<MovementResponse>> movements(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(inventoryService.movements(
                PageRequest.of(page, Math.min(size, 100), Sort.by("createdAt").descending())));
    }

    @PostMapping("/{id}/adjust")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public ResponseEntity<InventoryResponse> adjust(@PathVariable Long id,
                                                     @Valid @RequestBody AdjustRequest request) {
        inventoryService.adjust(id, request, null);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{id}/transfer")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public ResponseEntity<Void> transfer(@PathVariable Long id,
                                         @Valid @RequestBody TransferRequest request) {
        inventoryService.transfer(id, request, null);
        return ResponseEntity.noContent().build();
    }
}
