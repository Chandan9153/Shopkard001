package com.urbanthreads.ecommerce.controller;

import com.urbanthreads.ecommerce.dto.AddToCartRequest;
import com.urbanthreads.ecommerce.dto.CartResponse;
import com.urbanthreads.ecommerce.dto.UpdateCartRequest;
import com.urbanthreads.ecommerce.service.CartService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/cart")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping("/count")
    public ResponseEntity<?> getCartCount(Authentication authentication) {
        int count = cartService.getCartCount(authentication.getName());
        return ResponseEntity.ok(Map.of("count", count));
    }

    @GetMapping
    public ResponseEntity<CartResponse> getCart(Authentication authentication) {
        return ResponseEntity.ok(cartService.getCart(authentication.getName()));
    }

    @PostMapping("/add")
    public ResponseEntity<?> addToCart(@Valid @RequestBody AddToCartRequest request, Authentication authentication) {
        try {
            cartService.addToCart(authentication.getName(), request);
            return ResponseEntity.ok(Map.of("message", "Item added to cart"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        }
    }

    @PutMapping("/update")
    public ResponseEntity<?> updateCart(@Valid @RequestBody UpdateCartRequest request, Authentication authentication) {
        try {
            cartService.updateCart(authentication.getName(), request);
            return ResponseEntity.ok(Map.of("message", "Cart updated"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        }
    }

    @DeleteMapping("/remove")
    public ResponseEntity<?> removeFromCart(@RequestParam Long productId,
                                            @RequestParam(required = false) String size,
                                            Authentication authentication) {
        cartService.removeFromCart(authentication.getName(), productId, size);
        return ResponseEntity.ok(Map.of("message", "Item removed from cart"));
    }
}
