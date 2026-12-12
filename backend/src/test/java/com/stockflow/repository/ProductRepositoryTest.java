package com.stockflow.repository;

import com.stockflow.entity.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
class ProductRepositoryTest {

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:repo_test;DB_CLOSE_DELAY=-1;MODE=MySQL");
        registry.add("spring.datasource.driver-class-name", () -> "org.h2.Driver");
        registry.add("spring.datasource.username", () -> "sa");
        registry.add("spring.datasource.password", () -> "");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
        registry.add("spring.jpa.properties.hibernate.dialect", () -> "org.hibernate.dialect.H2Dialect");
    }

    @Autowired ProductRepository productRepository;
    @Autowired WarehouseRepository warehouseRepository;
    @Autowired InventoryRepository inventoryRepository;
    @Autowired TestEntityManager em;

    private Category category() {
        return em.persist(Category.builder().name("Cat" + System.nanoTime()).build());
    }

    @Test
    void saveAndFindBySku() {
        Category c = category();
        Product p = em.persist(Product.builder()
                .sku("T-1").name("Test").category(c)
                .unitPrice(new BigDecimal("9.99")).active(true).build());

        Optional<Product> found = productRepository.findBySku("T-1");
        assertTrue(found.isPresent());
        assertEquals("Test", found.get().getName());
        assertTrue(productRepository.existsBySku("T-1"));
    }

    @Test
    void inventoryUniquePerProductWarehouse() {
        Category c = category();
        Product p = em.persist(Product.builder()
                .sku("T-2").name("P2").category(c)
                .unitPrice(BigDecimal.ONE).build());
        Warehouse w = em.persist(Warehouse.builder().code("W" + System.nanoTime() % 10000).name("W").build());

        inventoryRepository.save(Inventory.builder()
                .product(p).warehouse(w).physicalQty(5).reservedQty(1).build());
        em.flush();

        Optional<Inventory> inv = inventoryRepository.findByProductIdAndWarehouseId(p.getId(), w.getId());
        assertTrue(inv.isPresent());
        assertEquals(5, inv.get().getPhysicalQty());
        assertEquals(4, inv.get().getAvailable());
    }
}
