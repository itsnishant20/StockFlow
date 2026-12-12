package com.stockflow.service;

import com.stockflow.dto.WarehouseDtos.WarehouseRequest;
import com.stockflow.dto.WarehouseDtos.WarehouseResponse;
import com.stockflow.entity.Warehouse;
import com.stockflow.exception.BusinessException;
import com.stockflow.exception.ResourceNotFoundException;
import com.stockflow.repository.WarehouseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class WarehouseService {

    private final WarehouseRepository warehouseRepository;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public List<WarehouseResponse> list() {
        return warehouseRepository.findAll().stream()
                .sorted((a, b) -> a.getCode().compareToIgnoreCase(b.getCode()))
                .map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public WarehouseResponse get(Long id) {
        return toResponse(find(id));
    }

    @Transactional
    public WarehouseResponse create(WarehouseRequest req) {
        if (warehouseRepository.existsByCode(req.code())) {
            throw new BusinessException("Warehouse code already exists");
        }
        Warehouse saved = warehouseRepository.save(Warehouse.builder()
                .code(req.code()).name(req.name()).address(req.address())
                .city(req.city()).managerName(req.managerName())
                .active(req.active() == null || req.active()).build());
        auditService.log("CREATE", "WAREHOUSE", saved.getId(), "Created warehouse " + saved.getCode());
        return toResponse(saved);
    }

    @Transactional
    public WarehouseResponse update(Long id, WarehouseRequest req) {
        Warehouse w = find(id);
        if (!w.getCode().equals(req.code()) && warehouseRepository.existsByCode(req.code())) {
            throw new BusinessException("Warehouse code already exists");
        }
        w.setCode(req.code());
        w.setName(req.name());
        w.setAddress(req.address());
        w.setCity(req.city());
        w.setManagerName(req.managerName());
        if (req.active() != null) w.setActive(req.active());
        Warehouse saved = warehouseRepository.save(w);
        auditService.log("UPDATE", "WAREHOUSE", id, "Updated warehouse " + saved.getCode());
        return toResponse(saved);
    }

    @Transactional
    public void delete(Long id) {
        Warehouse w = find(id);
        w.setActive(false);
        warehouseRepository.save(w);
        auditService.log("DEACTIVATE", "WAREHOUSE", id, "Deactivated warehouse " + w.getCode());
    }

    public Warehouse findEntity(Long id) {
        return find(id);
    }

    private Warehouse find(Long id) {
        return warehouseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found: " + id));
    }

    private WarehouseResponse toResponse(Warehouse w) {
        return new WarehouseResponse(w.getId(), w.getCode(), w.getName(), w.getAddress(),
                w.getCity(), w.getManagerName(), w.isActive());
    }
}
