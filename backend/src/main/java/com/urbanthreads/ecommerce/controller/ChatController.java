package com.urbanthreads.ecommerce.controller;

import com.urbanthreads.ecommerce.dto.ChatRequest;
import com.urbanthreads.ecommerce.dto.ChatResponse;
import com.urbanthreads.ecommerce.service.ChatService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping
    public ResponseEntity<?> chat(@RequestBody ChatRequest request, Authentication authentication) {
        try {
            String username = (authentication != null && authentication.isAuthenticated()
                    && !"anonymousUser".equals(authentication.getName()))
                    ? authentication.getName()
                    : null;
            ChatResponse response = chatService.handleUserMessage(request, username);
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/history")
    public ResponseEntity<?> getHistory(@RequestParam(required = false) String sessionKey) {
        return ResponseEntity.ok(chatService.getSessionHistory(sessionKey));
    }
}
