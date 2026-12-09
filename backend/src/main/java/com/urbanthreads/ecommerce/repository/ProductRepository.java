package com.urbanthreads.ecommerce.repository;

import com.urbanthreads.ecommerce.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {
    List<Product> findByCategory_CategoryNameIgnoreCase(String categoryName);
    boolean existsByNameIgnoreCase(String name);
}
