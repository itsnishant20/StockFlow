package com.stockflow.controller;

import com.stockflow.dto.PurchaseOrderDtos.PORequest;
import com.stockflow.dto.PurchaseOrderDtos.POResponse;
import com.stockflow.entity.PurchaseOrderStatus;
import com.stockflow.service.PurchaseOrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/purchase-orders")
@RequiredArgsConstructor
public class PurchaseOrderController {

    private final PurchaseOrderService poService;

    @GetMapping
    public ResponseEntity<Page<POResponse>> search(
            @RequestParam(required = false) PurchaseOrderStatus status,
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(poService.search(status, supplierId, search,
                PageRequest.of(page, Math.min(size, 100), Sort.by("orderDate").descending())));
    }

    @GetMapping("/{id}")
    public ResponseEntity<POResponse> get(@PathVariable Long id) {
        return ResponseEntity.ok(poService.get(id));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public ResponseEntity<POResponse> create(@Valid @RequestBody PORequest request) {
        return ResponseEntity.ok(poService.create(request));
    }

    @PostMapping("/{id}/send")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public ResponseEntity<POResponse> send(@PathVariable Long id) {
        return ResponseEntity.ok(poService.send(id));
    }

    @PostMapping("/{id}/receive")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','STAFF')")
    public ResponseEntity<POResponse> receive(@PathVariable Long id,
                                               @RequestParam(required = false) String note) {
        return ResponseEntity.ok(poService.receive(id, note));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public ResponseEntity<POResponse> cancel(@PathVariable Long id) {
        return ResponseEntity.ok(poService.cancel(id));
    }
}
