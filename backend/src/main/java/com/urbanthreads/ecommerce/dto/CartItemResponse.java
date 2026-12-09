package com.urbanthreads.ecommerce.dto;

import java.math.BigDecimal;

public class CartItemResponse {
    private Long productId;
    private String name;
    private String firstImageUrl;
    private BigDecimal unitPrice;
    private Integer quantity;
    private String size;
    private BigDecimal itemTotal;

    public CartItemResponse() {}

    public CartItemResponse(Long productId, String name, String firstImageUrl, BigDecimal unitPrice, Integer quantity, String size, BigDecimal itemTotal) {
        this.productId = productId;
        this.name = name;
        this.firstImageUrl = firstImageUrl;
        this.unitPrice = unitPrice;
        this.quantity = quantity;
        this.size = size;
        this.itemTotal = itemTotal;
    }

    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getFirstImageUrl() { return firstImageUrl; }
    public void setFirstImageUrl(String firstImageUrl) { this.firstImageUrl = firstImageUrl; }

    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }

    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }

    public String getSize() { return size; }
    public void setSize(String size) { this.size = size; }

    public BigDecimal getItemTotal() { return itemTotal; }
    public void setItemTotal(BigDecimal itemTotal) { this.itemTotal = itemTotal; }
}
