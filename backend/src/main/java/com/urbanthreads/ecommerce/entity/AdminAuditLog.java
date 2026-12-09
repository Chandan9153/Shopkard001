package com.urbanthreads.ecommerce.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "admin_audit_logs")
public class AdminAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "admin_username", nullable = false, length = 80)
    private String adminUsername;

    @Column(name = "action_type", nullable = false, length = 50)
    private String actionType;

    @Column(name = "target_entity", nullable = false, length = 50)
    private String targetEntity;

    @Column(name = "target_id", length = 120)
    private String targetId;

    @Column(name = "details", nullable = false, length = 600)
    private String details;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    public AdminAuditLog() {}

    public AdminAuditLog(String adminUsername, String actionType, String targetEntity, String targetId, String details) {
        this.adminUsername = adminUsername;
        this.actionType = actionType;
        this.targetEntity = targetEntity;
        this.targetId = targetId;
        this.details = details;
    }

    public Long getId() { return id; }
    public String getAdminUsername() { return adminUsername; }
    public String getActionType() { return actionType; }
    public String getTargetEntity() { return targetEntity; }
    public String getTargetId() { return targetId; }
    public String getDetails() { return details; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
