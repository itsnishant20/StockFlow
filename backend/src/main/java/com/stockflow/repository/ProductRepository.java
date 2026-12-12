package com.stockflow.repository;

import com.stockflow.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {
    Optional<Product> findBySku(String sku);
    boolean existsBySku(String sku);
    long countByActiveTrue();

    @Query("SELECT p FROM Product p WHERE p.active = true AND " +
            "(:search IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%')) " +
            "OR LOWER(p.sku) LIKE LOWER(CONCAT('%', :search, '%')) " +
            "OR LOWER(p.category.name) LIKE LOWER(CONCAT('%', :search, '%'))) " +
            "AND (:categoryId IS NULL OR p.category.id = :categoryId) " +
            "AND (:activeOnly = false OR p.active = true)")
    Page<Product> search(@Param("search") String search,
                         @Param("categoryId") Long categoryId,
                         @Param("activeOnly") boolean activeOnly,
                         Pageable pageable);

    @Query(value = """
            SELECT p.* FROM products p
            WHERE p.active = 1
              AND COALESCE((SELECT SUM(i.physical_qty - i.reserved_qty)
                            FROM inventory i WHERE i.product_id = p.id), 0) <= p.reorder_level
            ORDER BY p.name
            """, nativeQuery = true)
    java.util.List<Product> findLowStockProducts();
}
