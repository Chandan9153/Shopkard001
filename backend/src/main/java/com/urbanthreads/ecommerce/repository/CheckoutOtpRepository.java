package com.urbanthreads.ecommerce.repository;

import com.urbanthreads.ecommerce.entity.CheckoutOtp;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface CheckoutOtpRepository extends JpaRepository<CheckoutOtp, Long> {
    Optional<CheckoutOtp> findTopByUserIdAndEmailAndUsedFalseOrderByCreatedAtDesc(Long userId, String email);
    long countByEmailAndCreatedAtAfter(String email, LocalDateTime since);
}
