package com.urbanthreads.ecommerce.dto;

import java.time.LocalDateTime;

public class ReviewResponse {
    private Long id;
    private String reviewerName;
    private Integer rating;
    private String title;
    private String comment;
    private boolean verifiedPurchase;
    private int helpfulCount;
    private LocalDateTime createdAt;

    public ReviewResponse() {}

    public ReviewResponse(Long id, String reviewerName, Integer rating, String title, String comment,
                          boolean verifiedPurchase, int helpfulCount, LocalDateTime createdAt) {
        this.id = id;
        this.reviewerName = reviewerName;
        this.rating = rating;
        this.title = title;
        this.comment = comment;
        this.verifiedPurchase = verifiedPurchase;
        this.helpfulCount = helpfulCount;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public String getReviewerName() { return reviewerName; }
    public Integer getRating() { return rating; }
    public String getTitle() { return title; }
    public String getComment() { return comment; }
    public boolean isVerifiedPurchase() { return verifiedPurchase; }
    public int getHelpfulCount() { return helpfulCount; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
