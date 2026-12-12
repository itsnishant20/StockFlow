package com.stockflow.repository;

import com.stockflow.entity.Customer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CustomerRepository extends JpaRepository<Customer, Long> {
    Optional<Customer> findByCode(String code);
    boolean existsByCode(String code);

    @Query("SELECT c FROM Customer c WHERE (:search IS NULL OR LOWER(c.name) LIKE LOWER(CONCAT('%',:search,'%')) " +
            "OR LOWER(c.code) LIKE LOWER(CONCAT('%',:search,'%')) OR LOWER(c.email) LIKE LOWER(CONCAT('%',:search,'%'))) " +
            "AND (:activeOnly = false OR c.active = true)")
    Page<Customer> search(@Param("search") String search, @Param("activeOnly") boolean activeOnly, Pageable pageable);
}
