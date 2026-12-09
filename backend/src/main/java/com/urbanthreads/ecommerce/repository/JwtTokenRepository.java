package com.urbanthreads.ecommerce.repository;

import com.urbanthreads.ecommerce.entity.JwtToken;
import com.urbanthreads.ecommerce.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface JwtTokenRepository extends JpaRepository<JwtToken, Long> {
    Optional<JwtToken> findByToken(String token);
    Optional<JwtToken> findFirstByToken(String token);
    void deleteByToken(String token);
    void deleteByUser(User user);
}
