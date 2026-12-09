package com.urbanthreads.ecommerce.repository;

import com.urbanthreads.ecommerce.entity.Faq;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FaqRepository extends JpaRepository<Faq, Long> {
    List<Faq> findByActiveTrueOrderByIdAsc();
    List<Faq> findAllByOrderByIdAsc();
}
