package com.urbanthreads.ecommerce.entity;

import jakarta.persistence.*;

@Entity
@Table(
    name = "cart_items",
    indexes = {
        @Index(name = "idx_cart_items_user", columnList = "user_id"),
        @Index(name = "idx_cart_items_product", columnList = "product_id")
    }
)
public class CartItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(nullable = false)
    private Integer quantity;

    @Column(length = 20)
    private String size = "M";

    public CartItem() {}

    public CartItem(User user, Product product, Integer quantity, String size) {
        this.user = user;
        this.product = product;
        this.quantity = quantity;
        this.size = (size != null && !size.isBlank()) ? size.trim() : "M";
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public Product getProduct() { return product; }
    public void setProduct(Product product) { this.product = product; }

    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }

    public String getSize() { return size != null ? size : "M"; }
    public void setSize(String size) { this.size = size; }
}
