package com.urbanthreads.ecommerce.repository;

import com.urbanthreads.ecommerce.entity.SavedAddress;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SavedAddressRepository extends JpaRepository<SavedAddress, Long> {
    List<SavedAddress> findByUser_UserIdOrderByIsDefaultDescUpdatedAtDesc(Long userId);
    Optional<SavedAddress> findByIdAndUser_UserId(Long id, Long userId);
}
