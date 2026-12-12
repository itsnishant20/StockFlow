package com.stockflow.repository;

import com.stockflow.entity.OrderStatus;
import com.stockflow.entity.SalesOrder;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SalesOrderRepository extends JpaRepository<SalesOrder, Long> {
    Optional<SalesOrder> findByOrderNumber(String orderNumber);
    long countByStatus(OrderStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM SalesOrder o WHERE o.id = :id")
    Optional<SalesOrder> findByIdForUpdate(@Param("id") Long id);

    @Query("SELECT o FROM SalesOrder o LEFT JOIN FETCH o.items LEFT JOIN FETCH o.customer " +
            "WHERE (:status IS NULL OR o.status = :status) " +
            "AND (:customerId IS NULL OR o.customer.id = :customerId) " +
            "AND (:search IS NULL OR LOWER(o.orderNumber) LIKE LOWER(CONCAT('%',:search,'%'))) " +
            "ORDER BY o.orderDate DESC")
    Page<SalesOrder> search(@Param("status") OrderStatus status,
                            @Param("customerId") Long customerId,
                            @Param("search") String search,
                            Pageable pageable);
}
