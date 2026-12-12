package com.stockflow.repository;

import com.stockflow.entity.Supplier;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SupplierRepository extends JpaRepository<Supplier, Long> {
    Optional<Supplier> findByCode(String code);
    boolean existsByCode(String code);

    @Query("SELECT s FROM Supplier s WHERE (:search IS NULL OR LOWER(s.name) LIKE LOWER(CONCAT('%',:search,'%')) " +
            "OR LOWER(s.code) LIKE LOWER(CONCAT('%',:search,'%'))) AND (:activeOnly = false OR s.active = true)")
    Page<Supplier> search(@Param("search") String search, @Param("activeOnly") boolean activeOnly, Pageable pageable);
}
