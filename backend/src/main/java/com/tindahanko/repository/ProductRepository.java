package com.tindahanko.repository;

import com.tindahanko.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {
    List<Product> findByActiveTrueOrderByProductNameAsc();
    boolean existsByProductNameIgnoreCaseAndActiveTrue(String productName);
    boolean existsByProductNameIgnoreCaseAndActiveTrueAndProductIdNot(String productName, Long productId);

    @Query("SELECT DISTINCT p.category FROM Product p WHERE p.active = true ORDER BY p.category ASC")
    List<String> findDistinctActiveCategories();

    @Query("SELECT p FROM Product p WHERE p.active = true AND p.stockQty <= p.reorderThreshold ORDER BY p.stockQty ASC")
    List<Product> findLowStockActiveProducts();
}
