package com.urbanthreads.ecommerce.repository;

import com.urbanthreads.ecommerce.entity.WishlistItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface WishlistItemRepository extends JpaRepository<WishlistItem, Long> {
    List<WishlistItem> findByUser_UserIdOrderByCreatedAtDesc(Long userId);
    Optional<WishlistItem> findByUser_UserIdAndProduct_ProductId(Long userId, Long productId);
    void deleteByUser_UserIdAndProduct_ProductId(Long userId, Long productId);
    void deleteByProduct_ProductId(Long productId);
}
