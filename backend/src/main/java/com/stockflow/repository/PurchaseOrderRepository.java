package com.stockflow.repository;

import com.stockflow.entity.PurchaseOrder;
import com.stockflow.entity.PurchaseOrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long> {
    Optional<PurchaseOrder> findByPoNumber(String poNumber);

    @Query("SELECT po FROM PurchaseOrder po WHERE (:status IS NULL OR po.status = :status) " +
            "AND (:supplierId IS NULL OR po.supplier.id = :supplierId) " +
            "AND (:search IS NULL OR LOWER(po.poNumber) LIKE LOWER(CONCAT('%',:search,'%')))")
    Page<PurchaseOrder> search(@Param("status") PurchaseOrderStatus status,
                               @Param("supplierId") Long supplierId,
                               @Param("search") String search,
                               Pageable pageable);
}
