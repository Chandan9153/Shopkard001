package com.urbanthreads.ecommerce.controller;

import com.urbanthreads.ecommerce.service.SupportQueryService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
public class SupportQueryController {

    private final SupportQueryService supportQueryService;

    public SupportQueryController(SupportQueryService supportQueryService) {
        this.supportQueryService = supportQueryService;
    }

    @GetMapping("/api/support/info")
    public ResponseEntity<?> getPublicSupportInfo() {
        return ResponseEntity.ok(supportQueryService.getPublicSupportInfo());
    }

    @GetMapping("/api/support/queries")
    public ResponseEntity<?> getMyQueries(Authentication authentication) {
        return ResponseEntity.ok(supportQueryService.getQueriesForUser(authentication.getName()));
    }

    @PostMapping("/api/support/queries")
    public ResponseEntity<?> submitQuery(@RequestBody(required = false) Map<String, String> payload,
                                         Authentication authentication) {
        try {
            String category = payload != null ? payload.get("category") : null;
            String subject = payload != null ? payload.get("subject") : null;
            String question = payload != null ? payload.get("question") : null;
            String orderId = payload != null ? payload.get("orderId") : null;
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(supportQueryService.submitQuery(authentication.getName(), category, subject, question, orderId));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/admin/queries")
    public ResponseEntity<?> getAllQueriesForAdmin() {
        return ResponseEntity.ok(supportQueryService.getAllQueriesForAdmin());
    }

    @PutMapping("/admin/queries/{id}/reply")
    public ResponseEntity<?> replyToQuery(@PathVariable Long id,
                                          @RequestBody(required = false) Map<String, String> payload,
                                          Authentication authentication) {
        try {
            String reply = payload != null ? payload.get("adminReply") : null;
            String status = payload != null ? payload.get("status") : "ANSWERED";
            return ResponseEntity.ok(supportQueryService.replyToQuery(
                    id, reply, status, authentication != null ? authentication.getName() : "admin"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
