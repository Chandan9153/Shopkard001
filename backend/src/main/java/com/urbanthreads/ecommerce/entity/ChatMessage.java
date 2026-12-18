package com.urbanthreads.ecommerce.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "chat_messages",
    indexes = {
        @Index(name = "idx_chat_messages_session", columnList = "session_id"),
        @Index(name = "idx_chat_messages_unanswered", columnList = "unanswered")
    }
)
public class ChatMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id", nullable = false)
    private ChatSession session;

    @Column(name = "user_message", nullable = false, length = 1000)
    private String userMessage;

    @Column(name = "bot_reply", nullable = false, length = 2000)
    private String botReply;

    @Column(name = "detected_intent", nullable = false, length = 50)
    private String detectedIntent;

    @Column(name = "matched_faq_id")
    private Long matchedFaqId;

    @Column(name = "unanswered", nullable = false)
    private boolean unanswered = false;

    @Column(name = "resolved_by_admin", nullable = false)
    private boolean resolvedByAdmin = false;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public ChatSession getSession() { return session; }
    public void setSession(ChatSession session) { this.session = session; }

    public String getUserMessage() { return userMessage; }
    public void setUserMessage(String userMessage) { this.userMessage = userMessage; }

    public String getBotReply() { return botReply; }
    public void setBotReply(String botReply) { this.botReply = botReply; }

    public String getDetectedIntent() { return detectedIntent; }
    public void setDetectedIntent(String detectedIntent) { this.detectedIntent = detectedIntent; }

    public Long getMatchedFaqId() { return matchedFaqId; }
    public void setMatchedFaqId(Long matchedFaqId) { this.matchedFaqId = matchedFaqId; }

    public boolean isUnanswered() { return unanswered; }
    public void setUnanswered(boolean unanswered) { this.unanswered = unanswered; }

    public boolean isResolvedByAdmin() { return resolvedByAdmin; }
    public void setResolvedByAdmin(boolean resolvedByAdmin) { this.resolvedByAdmin = resolvedByAdmin; }

    public LocalDateTime getCreatedAt() { return createdAt; }
}
