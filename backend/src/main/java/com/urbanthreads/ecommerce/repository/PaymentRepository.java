package com.urbanthreads.ecommerce.repository;

import com.urbanthreads.ecommerce.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Optional<Payment> findFirstByOrder_OrderIdOrderByIdDesc(String orderId);
    Optional<Payment> findFirstByRazorpayOrderIdOrderByIdDesc(String razorpayOrderId);
    List<Payment> findByUser_UserIdOrderByCreatedAtDesc(Long userId);
}
