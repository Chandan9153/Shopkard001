package com.urbanthreads.ecommerce.service;

import com.urbanthreads.ecommerce.dto.ReviewRequest;
import com.urbanthreads.ecommerce.dto.ReviewResponse;
import com.urbanthreads.ecommerce.entity.OrderStatus;
import com.urbanthreads.ecommerce.entity.Product;
import com.urbanthreads.ecommerce.entity.ProductReview;
import com.urbanthreads.ecommerce.entity.User;
import com.urbanthreads.ecommerce.repository.OrderItemRepository;
import com.urbanthreads.ecommerce.repository.ProductRepository;
import com.urbanthreads.ecommerce.repository.ProductReviewRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class ReviewService {

    private final ProductReviewRepository reviewRepository;
    private final ProductRepository productRepository;
    private final OrderItemRepository orderItemRepository;
    private final AuthService authService;

    public ReviewService(ProductReviewRepository reviewRepository,
                         ProductRepository productRepository,
                         OrderItemRepository orderItemRepository,
                         AuthService authService) {
        this.reviewRepository = reviewRepository;
        this.productRepository = productRepository;
        this.orderItemRepository = orderItemRepository;
        this.authService = authService;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getProductReviews(Long productId) {
        if (!productRepository.existsById(productId)) {
            throw new IllegalArgumentException("Product not found: " + productId);
        }
        return buildSummary(reviewRepository.findByProduct_ProductIdOrderByCreatedAtDesc(productId)
                .stream().filter(r -> !r.isHiddenByAdmin()).collect(Collectors.toList()));
    }

    @Transactional
    public Map<String, Object> addReview(Long productId, String username, ReviewRequest request) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found: " + productId));
        User user = authService.getUserByUsername(username);

        boolean verified = orderItemRepository.existsByProduct_ProductIdAndOrder_User_UserIdAndOrder_Status(
                productId, user.getUserId(), OrderStatus.SUCCESS);

        String title = request.getTitle() != null && !request.getTitle().trim().isEmpty()
                ? request.getTitle().trim()
                : defaultTitleForRating(request.getRating());

        ProductReview saved = reviewRepository.save(new ProductReview(
                product,
                user,
                user.getUsername(),
                request.getRating(),
                title,
                request.getComment().trim(),
                verified,
                0
        ));

        Map<String, Object> res = buildSummary(reviewRepository.findByProduct_ProductIdOrderByCreatedAtDesc(productId)
                .stream().filter(r -> !r.isHiddenByAdmin()).collect(Collectors.toList()));
        res.put("newReview", toResponse(saved));
        return res;
    }

    @Transactional
    public Map<String, Object> markHelpful(Long reviewId) {
        ProductReview review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("Review not found: " + reviewId));
        review.setHelpfulCount(review.getHelpfulCount() + 1);
        ProductReview updated = reviewRepository.save(review);
        return Map.of("reviewId", updated.getId(), "helpfulCount", updated.getHelpfulCount());
    }

    private Map<String, Object> buildSummary(List<ProductReview> reviews) {
        int total = reviews.size();
        double avg = total == 0
                ? 0.0
                : Math.round((reviews.stream().mapToInt(ProductReview::getRating).average().orElse(0.0)) * 10.0) / 10.0;

        Map<Integer, Long> breakdown = new LinkedHashMap<>();
        for (int star = 5; star >= 1; star--) {
            final int s = star;
            breakdown.put(star, reviews.stream().filter(r -> r.getRating() == s).count());
        }

        List<ReviewResponse> responseList = reviews.stream()
                .map(this::toResponse)
                .collect(Collectors.toList());

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("averageRating", avg);
        summary.put("totalReviews", total);
        summary.put("breakdown", breakdown);
        summary.put("reviews", responseList);
        return summary;
    }

    private ReviewResponse toResponse(ProductReview review) {
        return new ReviewResponse(
                review.getId(),
                review.getReviewerName(),
                review.getRating(),
                review.getTitle(),
                review.getComment(),
                review.isVerifiedPurchase(),
                review.getHelpfulCount(),
                review.getCreatedAt()
        );
    }

    private String defaultTitleForRating(int rating) {
        return switch (rating) {
            case 5 -> "Excellent quality!";
            case 4 -> "Very good product";
            case 3 -> "Decent & comfortable";
            case 2 -> "Could be better";
            default -> "Not satisfied";
        };
    }
}
