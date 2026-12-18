package com.urbanthreads.ecommerce.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "product_sizes",
    uniqueConstraints = @UniqueConstraint(name = "uk_product_sizes_product_size", columnNames = {"product_id", "size_label"}),
    indexes = {
        @Index(name = "idx_product_sizes_product", columnList = "product_id"),
        @Index(name = "idx_product_sizes_size", columnList = "size_label")
    }
)
public class ProductSize {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false, foreignKey = @ForeignKey(name = "fk_product_sizes_product"))
    @JsonIgnore
    private Product product;

    @Column(name = "size_label", nullable = false, length = 20)
    private String size;

    @Column(nullable = false)
    private Integer stock = 0;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public ProductSize() {}

    public ProductSize(Product product, String size, Integer stock) {
        this.product = product;
        this.size = size;
        this.stock = stock != null ? Math.max(0, stock) : 0;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Product getProduct() { return product; }
    public void setProduct(Product product) { this.product = product; }

    public String getSize() { return size; }
    public void setSize(String size) { this.size = size; }

    public Integer getStock() { return stock; }
    public void setStock(Integer stock) { this.stock = stock != null ? Math.max(0, stock) : 0; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
