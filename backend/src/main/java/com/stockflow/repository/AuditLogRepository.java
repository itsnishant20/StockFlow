package com.stockflow.repository;

import com.stockflow.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    @Query("SELECT a FROM AuditLog a LEFT JOIN FETCH a.user WHERE (:action IS NULL OR a.action LIKE CONCAT('%',:action,'%')) " +
            "AND (:entityType IS NULL OR a.entityType = :entityType) " +
            "AND (:userId IS NULL OR a.user.id = :userId) " +
            "ORDER BY a.createdAt DESC")
    Page<AuditLog> search(@Param("action") String action,
                          @Param("entityType") String entityType,
                          @Param("userId") Long userId,
                          Pageable pageable);
}
