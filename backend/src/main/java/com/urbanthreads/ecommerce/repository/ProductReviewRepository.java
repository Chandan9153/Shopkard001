package com.urbanthreads.ecommerce.repository;

import com.urbanthreads.ecommerce.entity.ProductReview;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProductReviewRepository extends JpaRepository<ProductReview, Long> {
    List<ProductReview> findByProduct_ProductIdOrderByCreatedAtDesc(Long productId);
    List<ProductReview> findByProduct_ProductIdInOrderByCreatedAtDesc(java.util.Collection<Long> productIds);
    List<ProductReview> findByProduct_ProductIdAndHiddenByAdminFalseOrderByCreatedAtDesc(Long productId);
    List<ProductReview> findAllByOrderByCreatedAtDesc();
    List<ProductReview> findByUser_UserIdOrderByCreatedAtDesc(Long userId);
    long countByProduct_ProductId(Long productId);
    void deleteByProduct_ProductId(Long productId);
}
