package com.urbanthreads.ecommerce.controller;

import com.urbanthreads.ecommerce.service.WishlistService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/wishlist")
public class WishlistController {

    private final WishlistService wishlistService;

    public WishlistController(WishlistService wishlistService) {
        this.wishlistService = wishlistService;
    }

    @GetMapping
    public ResponseEntity<?> getWishlist(Authentication authentication) {
        return ResponseEntity.ok(wishlistService.getWishlist(authentication.getName()));
    }

    @GetMapping("/ids")
    public ResponseEntity<?> getWishlistIds(Authentication authentication) {
        return ResponseEntity.ok(Map.of("productIds", wishlistService.getWishlistProductIds(authentication.getName())));
    }

    @PostMapping("/toggle")
    public ResponseEntity<?> toggleWishlist(@RequestBody Map<String, Object> payload, Authentication authentication) {
        try {
            if (payload == null || payload.get("productId") == null) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", "Product ID is required"));
            }
            Long productId = Long.valueOf(payload.get("productId").toString());
            return ResponseEntity.ok(wishlistService.toggleWishlist(authentication.getName(), productId));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        }
    }

    @DeleteMapping("/remove")
    public ResponseEntity<?> removeFromWishlist(@RequestParam Long productId, Authentication authentication) {
        wishlistService.removeFromWishlist(authentication.getName(), productId);
        return ResponseEntity.ok(Map.of("message", "Removed from wishlist"));
    }
}
