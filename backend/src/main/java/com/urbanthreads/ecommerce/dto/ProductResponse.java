package com.urbanthreads.ecommerce.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public class ProductResponse {
    private Long id;
    private String name;
    private String description;
    private BigDecimal price;
    private BigDecimal originalPrice;
    private Integer stock;
    private String categoryName;
    private List<String> imageUrls;
    private Double rating;
    private Integer reviewCount;
    private List<String> sizes;
    private Map<String, Integer> sizeStock;
    private List<String> highlights;
    private Map<String, String> specifications;

    public ProductResponse() {}

    public ProductResponse(Long id, String name, String description, BigDecimal price, BigDecimal originalPrice,
                           Integer stock, String categoryName, List<String> imageUrls,
                           Double rating, Integer reviewCount, List<String> sizes,
                           List<String> highlights, Map<String, String> specifications) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.price = price;
        this.originalPrice = originalPrice;
        this.stock = stock;
        this.categoryName = categoryName;
        this.imageUrls = imageUrls;
        this.rating = rating;
        this.reviewCount = reviewCount;
        this.sizes = sizes;
        this.highlights = highlights;
        this.specifications = specifications;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public BigDecimal getOriginalPrice() { return originalPrice; }
    public void setOriginalPrice(BigDecimal originalPrice) { this.originalPrice = originalPrice; }

    public Integer getStock() { return stock; }
    public void setStock(Integer stock) { this.stock = stock; }

    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }

    public List<String> getImageUrls() { return imageUrls; }
    public void setImageUrls(List<String> imageUrls) { this.imageUrls = imageUrls; }

    public Double getRating() { return rating; }
    public void setRating(Double rating) { this.rating = rating; }

    public Integer getReviewCount() { return reviewCount; }
    public void setReviewCount(Integer reviewCount) { this.reviewCount = reviewCount; }

    public List<String> getSizes() { return sizes; }
    public void setSizes(List<String> sizes) { this.sizes = sizes; }

    public Map<String, Integer> getSizeStock() { return sizeStock; }
    public void setSizeStock(Map<String, Integer> sizeStock) { this.sizeStock = sizeStock; }

    public List<String> getHighlights() { return highlights; }
    public void setHighlights(List<String> highlights) { this.highlights = highlights; }

    public Map<String, String> getSpecifications() { return specifications; }
    public void setSpecifications(Map<String, String> specifications) { this.specifications = specifications; }
}
