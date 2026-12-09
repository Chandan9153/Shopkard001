package com.urbanthreads.ecommerce.repository;

import com.urbanthreads.ecommerce.entity.OrderItem;
import com.urbanthreads.ecommerce.entity.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {
    List<OrderItem> findByOrder_OrderId(String orderId);
    boolean existsByProduct_ProductIdAndOrder_User_UserIdAndOrder_Status(Long productId, Long userId, OrderStatus status);

    // Business report aggregation: Category-wise counts and sum of amounts on SUCCESS orders
    @Query("SELECT c.categoryName, COUNT(oi), SUM(oi.totalPrice) " +
           "FROM OrderItem oi " +
           "JOIN oi.product p " +
           "JOIN p.category c " +
           "JOIN oi.order o " +
           "WHERE o.status = :status AND o.createdAt BETWEEN :startDate AND :endDate " +
           "GROUP BY c.categoryName")
    List<Object[]> getCategorySalesBetweenDates(@Param("status") OrderStatus status,
                                               @Param("startDate") LocalDateTime startDate,
                                               @Param("endDate") LocalDateTime endDate);

    @Query("SELECT c.categoryName, COUNT(oi), SUM(oi.totalPrice) " +
           "FROM OrderItem oi " +
           "JOIN oi.product p " +
           "JOIN p.category c " +
           "JOIN oi.order o " +
           "WHERE o.status = :status " +
           "GROUP BY c.categoryName")
    List<Object[]> getOverallCategorySales(@Param("status") OrderStatus status);
}
