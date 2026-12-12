package com.stockflow.service;

import com.stockflow.dto.PartyDtos.PartyRequest;
import com.stockflow.dto.PartyDtos.PartyResponse;
import com.stockflow.entity.Supplier;
import com.stockflow.exception.BusinessException;
import com.stockflow.exception.ResourceNotFoundException;
import com.stockflow.repository.SupplierRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SupplierService {

    private final SupplierRepository supplierRepository;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public Page<PartyResponse> search(String search, boolean activeOnly, Pageable pageable) {
        String s = (search == null || search.isBlank()) ? null : search.trim();
        return supplierRepository.search(s, activeOnly, pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public PartyResponse get(Long id) {
        return toResponse(find(id));
    }

    @Transactional
    public PartyResponse create(PartyRequest req) {
        if (supplierRepository.existsByCode(req.code())) {
            throw new BusinessException("Supplier code already exists");
        }
        Supplier saved = supplierRepository.save(toEntity(req));
        auditService.log("CREATE", "SUPPLIER", saved.getId(), "Created supplier " + saved.getCode());
        return toResponse(saved);
    }

    @Transactional
    public PartyResponse update(Long id, PartyRequest req) {
        Supplier s = find(id);
        if (!s.getCode().equals(req.code()) && supplierRepository.existsByCode(req.code())) {
            throw new BusinessException("Supplier code already exists");
        }
        apply(s, req);
        Supplier saved = supplierRepository.save(s);
        auditService.log("UPDATE", "SUPPLIER", id, "Updated supplier " + saved.getCode());
        return toResponse(saved);
    }

    @Transactional
    public void delete(Long id) {
        Supplier s = find(id);
        s.setActive(false);
        supplierRepository.save(s);
        auditService.log("DEACTIVATE", "SUPPLIER", id, "Deactivated supplier " + s.getCode());
    }

    public Supplier findEntity(Long id) {
        return find(id);
    }

    private Supplier find(Long id) {
        return supplierRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found: " + id));
    }

    private Supplier toEntity(PartyRequest req) {
        Supplier s = new Supplier();
        apply(s, req);
        return s;
    }

    private void apply(Supplier s, PartyRequest req) {
        s.setCode(req.code());
        s.setName(req.name());
        s.setContactName(req.contactName());
        s.setEmail(req.email());
        s.setPhone(req.phone());
        s.setAddress(req.address());
        if (req.active() != null) s.setActive(req.active());
    }

    private PartyResponse toResponse(Supplier s) {
        return new PartyResponse(s.getId(), s.getCode(), s.getName(), s.getContactName(),
                s.getEmail(), s.getPhone(), s.getAddress(), s.isActive());
    }
}
