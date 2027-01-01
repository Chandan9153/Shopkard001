package com.urbanthreads.ecommerce.repository;

import com.urbanthreads.ecommerce.entity.Product;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {
    // Fetch images+category in the same query: lazy-loading them per product
    // is hundreds of round trips when the database is remote (Render -> Aiven).
    @EntityGraph(attributePaths = {"images", "category"})
    @Override
    List<Product> findAll();

    @EntityGraph(attributePaths = {"images", "category"})
    List<Product> findByCategory_CategoryNameIgnoreCase(String categoryName);
    boolean existsByNameIgnoreCase(String name);
}
