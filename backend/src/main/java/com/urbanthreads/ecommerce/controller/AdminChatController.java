package com.urbanthreads.ecommerce.controller;

import com.urbanthreads.ecommerce.dto.FaqRequest;
import com.urbanthreads.ecommerce.service.ChatService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/admin/chat")
public class AdminChatController {

    private final ChatService chatService;

    public AdminChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @GetMapping("/overview")
    public ResponseEntity<?> getChatOverview() {
        return ResponseEntity.ok(chatService.getAdminChatOverview());
    }

    @PutMapping("/unanswered/{id}/resolve")
    public ResponseEntity<?> resolveUnanswered(@PathVariable Long id,
                                               @RequestBody(required = false) FaqRequest faqRequest) {
        try {
            return ResponseEntity.ok(chatService.resolveUnansweredMessage(id, faqRequest));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/faqs")
    public ResponseEntity<?> listFaqs() {
        return ResponseEntity.ok(chatService.getAllFaqs());
    }

    @PostMapping("/faqs")
    public ResponseEntity<?> createFaq(@RequestBody FaqRequest request) {
        try {
            return ResponseEntity.status(HttpStatus.CREATED).body(chatService.createFaq(request));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PutMapping("/faqs/{id}")
    public ResponseEntity<?> updateFaq(@PathVariable Long id, @RequestBody FaqRequest request) {
        try {
            return ResponseEntity.ok(chatService.updateFaq(id, request));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @DeleteMapping("/faqs/{id}")
    public ResponseEntity<?> deleteFaq(@PathVariable Long id) {
        try {
            chatService.deleteFaq(id);
            return ResponseEntity.ok(Map.of("message", "FAQ deleted"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
