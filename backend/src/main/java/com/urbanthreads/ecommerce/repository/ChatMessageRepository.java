package com.urbanthreads.ecommerce.repository;

import com.urbanthreads.ecommerce.entity.ChatMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {
    List<ChatMessage> findBySession_IdOrderByCreatedAtAsc(Long sessionId);
    List<ChatMessage> findTop60ByOrderByCreatedAtDesc();
    List<ChatMessage> findByUnansweredTrueOrderByCreatedAtDesc();
    List<ChatMessage> findBySession_User_UserIdOrderByCreatedAtDesc(Long userId);
    long countByUnansweredTrueAndResolvedByAdminFalse();
}
