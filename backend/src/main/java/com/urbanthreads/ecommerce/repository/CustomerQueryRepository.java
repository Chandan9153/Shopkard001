package com.urbanthreads.ecommerce.repository;

import com.urbanthreads.ecommerce.entity.CustomerQuery;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CustomerQueryRepository extends JpaRepository<CustomerQuery, Long> {
    List<CustomerQuery> findByUser_UserIdOrderByCreatedAtDesc(Long userId);
    List<CustomerQuery> findAllByOrderByCreatedAtDesc();
    long countByStatusIgnoreCase(String status);
}
