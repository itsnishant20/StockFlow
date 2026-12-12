package com.stockflow.service;

import com.stockflow.dto.PartyDtos.PartyRequest;
import com.stockflow.dto.PartyDtos.PartyResponse;
import com.stockflow.entity.Customer;
import com.stockflow.exception.BusinessException;
import com.stockflow.exception.ResourceNotFoundException;
import com.stockflow.repository.CustomerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public Page<PartyResponse> search(String search, boolean activeOnly, Pageable pageable) {
        String s = (search == null || search.isBlank()) ? null : search.trim();
        return customerRepository.search(s, activeOnly, pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public PartyResponse get(Long id) {
        return toResponse(find(id));
    }

    @Transactional
    public PartyResponse create(PartyRequest req) {
        if (customerRepository.existsByCode(req.code())) {
            throw new BusinessException("Customer code already exists");
        }
        Customer saved = customerRepository.save(toEntity(req));
        auditService.log("CREATE", "CUSTOMER", saved.getId(), "Created customer " + saved.getCode());
        return toResponse(saved);
    }

    @Transactional
    public PartyResponse update(Long id, PartyRequest req) {
        Customer c = find(id);
        if (!c.getCode().equals(req.code()) && customerRepository.existsByCode(req.code())) {
            throw new BusinessException("Customer code already exists");
        }
        apply(c, req);
        Customer saved = customerRepository.save(c);
        auditService.log("UPDATE", "CUSTOMER", id, "Updated customer " + saved.getCode());
        return toResponse(saved);
    }

    @Transactional
    public void delete(Long id) {
        Customer c = find(id);
        c.setActive(false);
        customerRepository.save(c);
        auditService.log("DEACTIVATE", "CUSTOMER", id, "Deactivated customer " + c.getCode());
    }

    public Customer findEntity(Long id) {
        return find(id);
    }

    private Customer find(Long id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found: " + id));
    }

    private Customer toEntity(PartyRequest req) {
        Customer c = new Customer();
        apply(c, req);
        return c;
    }

    private void apply(Customer c, PartyRequest req) {
        c.setCode(req.code());
        c.setName(req.name());
        c.setContactName(req.contactName());
        c.setEmail(req.email());
        c.setPhone(req.phone());
        c.setAddress(req.address());
        if (req.active() != null) c.setActive(req.active());
    }

    private PartyResponse toResponse(Customer c) {
        return new PartyResponse(c.getId(), c.getCode(), c.getName(), c.getContactName(),
                c.getEmail(), c.getPhone(), c.getAddress(), c.isActive());
    }
}
