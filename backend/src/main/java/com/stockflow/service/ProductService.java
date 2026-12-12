package com.stockflow.service;

import com.stockflow.dto.ProductDtos.ProductRequest;
import com.stockflow.dto.ProductDtos.ProductResponse;
import com.stockflow.entity.Category;
import com.stockflow.entity.Product;
import com.stockflow.exception.BusinessException;
import com.stockflow.exception.ResourceNotFoundException;
import com.stockflow.repository.CategoryRepository;
import com.stockflow.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public Page<ProductResponse> search(String search, Long categoryId, boolean activeOnly, Pageable pageable) {
        String s = (search == null || search.isBlank()) ? null : search.trim();
        return productRepository.search(s, categoryId, activeOnly, pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public ProductResponse get(Long id) {
        return toResponse(find(id));
    }

    @Transactional
    public ProductResponse create(ProductRequest req) {
        if (productRepository.existsBySku(req.sku())) {
            throw new BusinessException("SKU already exists: " + req.sku());
        }
        Category category = categoryRepository.findById(req.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));
        Product product = Product.builder()
                .sku(req.sku()).name(req.name()).description(req.description())
                .category(category)
                .unitPrice(req.unitPrice()).costPrice(req.costPrice())
                .reorderLevel(req.reorderLevel() != null ? req.reorderLevel() : 10)
                .unit(req.unit() != null ? req.unit() : "pcs")
                .active(req.active() == null || req.active())
                .build();
        Product saved = productRepository.save(product);
        auditService.log("CREATE", "PRODUCT", saved.getId(), "Created product " + saved.getSku());
        return toResponse(saved);
    }

    @Transactional
    public ProductResponse update(Long id, ProductRequest req) {
        Product product = find(id);
        if (!product.getSku().equals(req.sku()) && productRepository.existsBySku(req.sku())) {
            throw new BusinessException("SKU already exists: " + req.sku());
        }
        Category category = categoryRepository.findById(req.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));
        product.setSku(req.sku());
        product.setName(req.name());
        product.setDescription(req.description());
        product.setCategory(category);
        product.setUnitPrice(req.unitPrice());
        product.setCostPrice(req.costPrice());
        if (req.reorderLevel() != null) product.setReorderLevel(req.reorderLevel());
        if (req.unit() != null) product.setUnit(req.unit());
        if (req.active() != null) product.setActive(req.active());
        Product saved = productRepository.save(product);
        auditService.log("UPDATE", "PRODUCT", saved.getId(), "Updated product " + saved.getSku());
        return toResponse(saved);
    }

    @Transactional
    public void delete(Long id) {
        Product product = find(id);
        product.setActive(false);
        productRepository.save(product);
        auditService.log("DEACTIVATE", "PRODUCT", id, "Deactivated product " + product.getSku());
    }

    public Product findEntity(Long id) {
        return find(id);
    }

    private Product find(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + id));
    }

    private ProductResponse toResponse(Product p) {
        return new ProductResponse(p.getId(), p.getSku(), p.getName(), p.getDescription(),
                p.getCategory().getId(), p.getCategory().getName(),
                p.getUnitPrice(), p.getCostPrice(), p.getReorderLevel(), p.getUnit(), p.isActive());
    }
}
