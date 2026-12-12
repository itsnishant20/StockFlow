package com.stockflow.controller;

import com.stockflow.dto.PageResponse;
import com.stockflow.entity.AuditLog;
import com.stockflow.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/audit-logs")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
public class AuditLogController {

    private final AuditLogRepository auditLogRepository;

    @GetMapping
    public ResponseEntity<PageResponse.Body<Map<String, Object>>> search(
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String entityType,
            @RequestParam(required = false) Long userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        Page<AuditLog> result = auditLogRepository.search(
                (action == null || action.isBlank()) ? null : action,
                (entityType == null || entityType.isBlank()) ? null : entityType,
                userId,
                PageRequest.of(page, Math.min(size, 100), Sort.by("createdAt").descending()));
        Page<Map<String, Object>> mapped = result.map(this::toMap);
        return ResponseEntity.ok(PageResponse.of(mapped));
    }

    private Map<String, Object> toMap(AuditLog a) {
        return Map.of(
                "id", a.getId(),
                "action", a.getAction() != null ? a.getAction() : "",
                "entityType", a.getEntityType() != null ? a.getEntityType() : "",
                "entityId", a.getEntityId() != null ? a.getEntityId() : 0,
                "details", a.getDetails() != null ? a.getDetails() : "",
                "username", a.getUser() != null ? a.getUser().getUsername() : "system",
                "ipAddress", a.getIpAddress() != null ? a.getIpAddress() : "",
                "createdAt", a.getCreatedAt() != null ? a.getCreatedAt().toString() : "");
    }
}
