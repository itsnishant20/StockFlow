package com.stockflow.repository;

import com.stockflow.entity.Payment;
import com.stockflow.entity.PaymentStatus;
import com.stockflow.entity.SalesOrder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Page<Payment> findAllByOrderByCreatedAtDesc(Pageable pageable);
    List<Payment> findBySalesOrderOrderByCreatedAtDesc(SalesOrder order);
    Optional<Payment> findByPaymentNumber(String paymentNumber);
    long countBySalesOrderAndStatus(SalesOrder order, PaymentStatus status);

    @Query(value = "SELECT COALESCE(SUM(amount),0) FROM payments WHERE status = 'COMPLETED'", nativeQuery = true)
    java.math.BigDecimal totalCompletedRevenue();

    @Query(value = """
            SELECT DATE_FORMAT(paid_at, '%Y-%m') AS month, COALESCE(SUM(amount),0) AS revenue, COUNT(*) AS cnt
            FROM payments
            WHERE status = 'COMPLETED' AND paid_at >= DATE_SUB(CURDATE(), INTERVAL 12 MONTH)
            GROUP BY month ORDER BY month
            """, nativeQuery = true)
    List<Object[]> monthlyRevenue();

    @Query(value = """
            SELECT p.sku, p.name, SUM(oi.quantity) AS units, SUM(oi.line_total) AS revenue
            FROM order_items oi
            JOIN sales_orders so ON so.id = oi.sales_order_id
            JOIN products p ON p.id = oi.product_id
            WHERE so.status NOT IN ('CANCELLED')
            GROUP BY p.id, p.sku, p.name
            ORDER BY units DESC
            LIMIT 5
            """, nativeQuery = true)
    List<Object[]> topSellingProducts();

    @Query("SELECT p FROM Payment p WHERE (:status IS NULL OR p.status = :status) " +
            "AND (:method IS NULL OR p.method = :method) " +
            "AND (:search IS NULL OR LOWER(p.paymentNumber) LIKE LOWER(CONCAT('%',:search,'%')))")
    Page<Payment> search(@Param("status") PaymentStatus status,
                         @Param("method") com.stockflow.entity.PaymentMethod method,
                         @Param("search") String search,
                         Pageable pageable);
}
