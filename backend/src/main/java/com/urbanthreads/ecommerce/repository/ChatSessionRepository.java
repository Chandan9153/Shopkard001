package com.urbanthreads.ecommerce.repository;

import com.urbanthreads.ecommerce.entity.ChatSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ChatSessionRepository extends JpaRepository<ChatSession, Long> {
    Optional<ChatSession> findBySessionKey(String sessionKey);
    List<ChatSession> findAllByOrderByUpdatedAtDesc();
}
