package com.urbanthreads.ecommerce.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "admin_report_logs")
public class AdminReportLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "report_type", nullable = false, length = 20)
    private String reportType; // CSV or PDF

    @Column(name = "report_scope", nullable = false, length = 120)
    private String reportScope;

    @Column(name = "generated_by", nullable = false, length = 80)
    private String generatedBy;

    @Column(name = "summary_text", length = 500)
    private String summaryText;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    public AdminReportLog() {}

    public AdminReportLog(String reportType, String reportScope, String generatedBy, String summaryText) {
        this.reportType = reportType;
        this.reportScope = reportScope;
        this.generatedBy = generatedBy;
        this.summaryText = summaryText;
    }

    public Long getId() { return id; }
    public String getReportType() { return reportType; }
    public String getReportScope() { return reportScope; }
    public String getGeneratedBy() { return generatedBy; }
    public String getSummaryText() { return summaryText; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
