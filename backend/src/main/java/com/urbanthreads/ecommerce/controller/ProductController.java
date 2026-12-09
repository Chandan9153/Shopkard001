package com.urbanthreads.ecommerce.controller;

import com.urbanthreads.ecommerce.dto.ProductResponse;
import com.urbanthreads.ecommerce.dto.ReviewRequest;
import com.urbanthreads.ecommerce.entity.Category;
import com.urbanthreads.ecommerce.service.ProductService;
import com.urbanthreads.ecommerce.service.ReviewService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
public class ProductController {

    private final ProductService productService;
    private final ReviewService reviewService;

    public ProductController(ProductService productService, ReviewService reviewService) {
        this.productService = productService;
        this.reviewService = reviewService;
    }

    @GetMapping("/api/categories")
    public ResponseEntity<List<Category>> getCategories() {
        return ResponseEntity.ok(productService.getAllCategories());
    }

    @GetMapping("/api/products")
    public ResponseEntity<Map<String, Object>> getProducts(
            @RequestParam(required = false) String category,
            Authentication authentication) {

        List<ProductResponse> products = productService.getProducts(category);
        Map<String, Object> response = new HashMap<>();
        response.put("products", products);
        response.put("username", authentication != null ? authentication.getName() : "");
        response.put("selectedCategory", category != null ? category : "All");

        return ResponseEntity.ok(response);
    }

    @GetMapping("/api/products/{productId}")
    public ResponseEntity<?> getProductById(@PathVariable Long productId) {
        try {
            return ResponseEntity.ok(productService.getProductById(productId));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/api/products/{productId}/similar")
    public ResponseEntity<?> getSimilarProducts(@PathVariable Long productId) {
        try {
            return ResponseEntity.ok(productService.getSimilarProducts(productId));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/api/products/{productId}/reviews")
    public ResponseEntity<?> getProductReviews(@PathVariable Long productId) {
        try {
            return ResponseEntity.ok(reviewService.getProductReviews(productId));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/api/products/{productId}/reviews")
    public ResponseEntity<?> addProductReview(@PathVariable Long productId,
                                              @Valid @RequestBody ReviewRequest request,
                                              Authentication authentication) {
        try {
            Map<String, Object> result = reviewService.addReview(productId, authentication.getName(), request);
            return ResponseEntity.status(HttpStatus.CREATED).body(result);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/api/products/reviews/{reviewId}/helpful")
    public ResponseEntity<?> markReviewHelpful(@PathVariable Long reviewId) {
        try {
            return ResponseEntity.ok(reviewService.markHelpful(reviewId));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", e.getMessage()));
        }
    }
}
