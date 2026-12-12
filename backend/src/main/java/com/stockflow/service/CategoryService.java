package com.stockflow.service;

import com.stockflow.dto.CategoryDtos.CategoryRequest;
import com.stockflow.dto.CategoryDtos.CategoryResponse;
import com.stockflow.entity.Category;
import com.stockflow.exception.BusinessException;
import com.stockflow.exception.ResourceNotFoundException;
import com.stockflow.repository.CategoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public List<CategoryResponse> list() {
        return categoryRepository.findAll().stream()
                .sorted((a, b) -> a.getName().compareToIgnoreCase(b.getName()))
                .map(this::toResponse).toList();
    }

    @Transactional
    public CategoryResponse create(CategoryRequest req) {
        if (categoryRepository.existsByName(req.name())) {
            throw new BusinessException("Category name already exists");
        }
        Category saved = categoryRepository.save(Category.builder()
                .name(req.name()).description(req.description())
                .active(req.active() == null || req.active()).build());
        auditService.log("CREATE", "CATEGORY", saved.getId(), "Created category " + saved.getName());
        return toResponse(saved);
    }

    @Transactional
    public CategoryResponse update(Long id, CategoryRequest req) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + id));
        if (!category.getName().equals(req.name()) && categoryRepository.existsByName(req.name())) {
            throw new BusinessException("Category name already exists");
        }
        category.setName(req.name());
        category.setDescription(req.description());
        if (req.active() != null) category.setActive(req.active());
        Category saved = categoryRepository.save(category);
        auditService.log("UPDATE", "CATEGORY", id, "Updated category " + saved.getName());
        return toResponse(saved);
    }

    @Transactional
    public void delete(Long id) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + id));
        category.setActive(false);
        categoryRepository.save(category);
        auditService.log("DEACTIVATE", "CATEGORY", id, "Deactivated category " + category.getName());
    }

    private CategoryResponse toResponse(Category c) {
        return new CategoryResponse(c.getId(), c.getName(), c.getDescription(), c.isActive());
    }
}
