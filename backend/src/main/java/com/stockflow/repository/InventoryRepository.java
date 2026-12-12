package com.stockflow.repository;

import com.stockflow.entity.Inventory;
import com.stockflow.entity.Product;
import com.stockflow.entity.Warehouse;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface InventoryRepository extends JpaRepository<Inventory, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM Inventory i WHERE i.product.id = :productId AND i.warehouse.id = :warehouseId")
    Optional<Inventory> findForUpdate(@Param("productId") Long productId,
                                      @Param("warehouseId") Long warehouseId);

    Optional<Inventory> findByProductIdAndWarehouseId(Long productId, Long warehouseId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM Inventory i WHERE i.id = :id")
    Optional<Inventory> findForUpdateById(@Param("id") Long id);

    List<Inventory> findByProduct(Product product);
    List<Inventory> findByWarehouse(Warehouse warehouse);

    @Query("SELECT i FROM Inventory i WHERE i.physicalQty - i.reservedQty <= :threshold")
    List<Inventory> findBelowAvailable(@Param("threshold") int threshold);

    @Query(value = """
            SELECT w.code AS warehouse, COALESCE(SUM(i.physical_qty),0) AS units,
                   COUNT(DISTINCT i.product_id) AS products
            FROM warehouses w
            LEFT JOIN inventory i ON i.warehouse_id = w.id
            WHERE w.active = 1
            GROUP BY w.id, w.code
            ORDER BY w.code
            """, nativeQuery = true)
    List<Object[]> warehouseStockDistribution();

    @Query(value = """
            SELECT p.sku, p.name, w.code AS warehouse, i.physical_qty, i.reserved_qty,
                   (i.physical_qty - i.reserved_qty) AS available, p.reorder_level
            FROM inventory i
            JOIN products p ON p.id = i.product_id
            JOIN warehouses w ON w.id = i.warehouse_id
            WHERE (i.physical_qty - i.reserved_qty) <= p.reorder_level
            ORDER BY (i.physical_qty - i.reserved_qty) ASC
            """, nativeQuery = true)
    List<Object[]> lowStockDetails();
}
