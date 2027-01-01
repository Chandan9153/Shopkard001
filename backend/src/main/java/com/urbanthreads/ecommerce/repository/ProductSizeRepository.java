package com.urbanthreads.ecommerce.repository;

import com.urbanthreads.ecommerce.entity.ProductSize;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProductSizeRepository extends JpaRepository<ProductSize, Long> {
    List<ProductSize> findByProduct_ProductIdOrderByIdAsc(Long productId);
    List<ProductSize> findByProduct_ProductIdInOrderByIdAsc(java.util.Collection<Long> productIds);
    Optional<ProductSize> findByProduct_ProductIdAndSizeIgnoreCase(Long productId, String size);
    void deleteByProduct_ProductId(Long productId);
}
