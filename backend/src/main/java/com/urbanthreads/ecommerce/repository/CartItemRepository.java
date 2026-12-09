package com.urbanthreads.ecommerce.repository;

import com.urbanthreads.ecommerce.entity.CartItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CartItemRepository extends JpaRepository<CartItem, Long> {
    List<CartItem> findByUser_UserId(Long userId);
    Optional<CartItem> findByUser_UserIdAndProduct_ProductId(Long userId, Long productId);
    Optional<CartItem> findByUser_UserIdAndProduct_ProductIdAndSize(Long userId, Long productId, String size);
    void deleteByUser_UserId(Long userId);
    void deleteByUser_UserIdAndProduct_ProductId(Long userId, Long productId);
    void deleteByUser_UserIdAndProduct_ProductIdAndSize(Long userId, Long productId, String size);
    void deleteByProduct_ProductId(Long productId);

    @Query("SELECT COALESCE(SUM(c.quantity), 0) FROM CartItem c WHERE c.user.userId = :userId")
    Integer sumQuantityByUserId(@Param("userId") Long userId);
}
