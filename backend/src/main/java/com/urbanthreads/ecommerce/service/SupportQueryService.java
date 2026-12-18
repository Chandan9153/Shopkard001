package com.urbanthreads.ecommerce.service;

import com.urbanthreads.ecommerce.entity.AdminAuditLog;
import com.urbanthreads.ecommerce.entity.CustomerQuery;
import com.urbanthreads.ecommerce.entity.StoreSettings;
import com.urbanthreads.ecommerce.entity.User;
import com.urbanthreads.ecommerce.repository.AdminAuditLogRepository;
import com.urbanthreads.ecommerce.repository.CustomerQueryRepository;
import com.urbanthreads.ecommerce.repository.StoreSettingsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class SupportQueryService {

    private final CustomerQueryRepository queryRepository;
    private final AuthService authService;
    private final StoreSettingsRepository storeSettingsRepository;
    private final AdminAuditLogRepository adminAuditLogRepository;

    public SupportQueryService(CustomerQueryRepository queryRepository,
                               AuthService authService,
                               StoreSettingsRepository storeSettingsRepository,
                               AdminAuditLogRepository adminAuditLogRepository) {
        this.queryRepository = queryRepository;
        this.authService = authService;
        this.storeSettingsRepository = storeSettingsRepository;
        this.adminAuditLogRepository = adminAuditLogRepository;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getPublicSupportInfo() {
        StoreSettings s = storeSettingsRepository.findById(1L).orElse(null);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("storeName", s != null && s.getStoreName() != null ? s.getStoreName() : "ShopKart");
        res.put("supportPhone", s != null && s.getSupportPhone() != null ? s.getSupportPhone() : "+91 800-123-4567");
        res.put("supportEmail", s != null && s.getSupportEmail() != null ? s.getSupportEmail() : "support@shopkart.com");
        res.put("supportHours", s != null && s.getSupportHours() != null ? s.getSupportHours() : "Mon-Sat, 9 AM - 7 PM IST");
        return res;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getQueriesForUser(String username) {
        User user = authService.getUserByUsername(username);
        return queryRepository.findByUser_UserIdOrderByCreatedAtDesc(user.getUserId())
                .stream()
                .map(this::toMap)
                .collect(Collectors.toList());
    }

    @Transactional
    public Map<String, Object> submitQuery(String username, String category, String subject, String question, String orderId) {
        User user = authService.getUserByUsername(username);
        String cleanSubject = subject == null ? "" : subject.trim();
        String cleanQuestion = question == null ? "" : question.trim();
        if (cleanSubject.isEmpty()) {
            throw new IllegalArgumentException("Please enter a subject for your question");
        }
        if (cleanQuestion.length() < 5) {
            throw new IllegalArgumentException("Please write your question or query (at least 5 characters)");
        }

        CustomerQuery q = new CustomerQuery();
        q.setUser(user);
        q.setCategory(category != null && !category.trim().isEmpty() ? category.trim() : "General");
        q.setSubject(cleanSubject);
        q.setQuestion(cleanQuestion);
        if (orderId != null && !orderId.trim().isEmpty()) {
            q.setOrderId(orderId.trim());
        }
        q.setStatus("OPEN");
        CustomerQuery saved = queryRepository.save(q);
        return toMap(saved);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getAllQueriesForAdmin() {
        return queryRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(this::toMap)
                .collect(Collectors.toList());
    }

    @Transactional
    public Map<String, Object> replyToQuery(Long queryId, String adminReply, String status, String adminUsername) {
        CustomerQuery q = queryRepository.findById(queryId)
                .orElseThrow(() -> new IllegalArgumentException("Query not found: " + queryId));

        String cleanReply = adminReply == null ? "" : adminReply.trim();
        if (cleanReply.isEmpty()) {
            throw new IllegalArgumentException("Admin reply cannot be empty");
        }

        q.setAdminReply(cleanReply);
        q.setStatus(status != null && !status.trim().isEmpty() ? status.trim().toUpperCase() : "ANSWERED");
        q.setRepliedBy(adminUsername);
        q.setRepliedAt(LocalDateTime.now());
        CustomerQuery saved = queryRepository.save(q);

        AdminAuditLog audit = new AdminAuditLog(
                adminUsername != null ? adminUsername : "admin",
                "CUSTOMER_QUERY_REPLY",
                "CustomerQuery",
                String.valueOf(queryId),
                "Replied to customer query '" + q.getSubject() + "'"
        );
        adminAuditLogRepository.save(audit);

        return toMap(saved);
    }

    private Map<String, Object> toMap(CustomerQuery q) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", q.getId());
        m.put("userId", q.getUser() != null ? q.getUser().getUserId() : null);
        m.put("username", q.getUser() != null ? q.getUser().getUsername() : "Customer");
        m.put("email", q.getUser() != null ? q.getUser().getEmail() : "");
        m.put("category", q.getCategory());
        m.put("subject", q.getSubject());
        m.put("question", q.getQuestion());
        m.put("orderId", q.getOrderId());
        m.put("status", q.getStatus());
        m.put("adminReply", q.getAdminReply());
        m.put("repliedBy", q.getRepliedBy());
        m.put("repliedAt", q.getRepliedAt());
        m.put("createdAt", q.getCreatedAt());
        return m;
    }
}
