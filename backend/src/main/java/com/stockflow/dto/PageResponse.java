package com.stockflow.dto;

import java.util.List;

public final class PageResponse<T> {
    private PageResponse() {}

    public record Body<T>(List<T> content, long totalElements, int totalPages, int page, int size) {}

    public static <T> Body<T> of(org.springframework.data.domain.Page<T> page) {
        return new Body<>(page.getContent(), page.getTotalElements(),
                page.getTotalPages(), page.getNumber(), page.getSize());
    }
}
