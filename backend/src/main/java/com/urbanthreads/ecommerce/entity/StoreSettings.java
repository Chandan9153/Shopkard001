package com.urbanthreads.ecommerce.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "store_settings")
public class StoreSettings {

    @Id
    private Long id = 1L;

    @Column(name = "store_name", nullable = false, length = 120)
    private String storeName = "ShopKart";

    @Column(name = "support_phone", length = 40)
    private String supportPhone = "+91 98765 43210";

    @Column(name = "support_email", length = 140)
    private String supportEmail = "support@shopkart.com";

    @Column(name = "support_hours", length = 140)
    private String supportHours = "Mon-Sat, 9:00 AM - 7:00 PM IST";

    @Column(name = "razorpay_test_key_id", length = 120)
    private String razorpayTestKeyId = "rzp_test_placeholder_id";

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    protected void touch() {
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getStoreName() { return storeName; }
    public void setStoreName(String storeName) { this.storeName = storeName; }

    public String getSupportPhone() { return supportPhone; }
    public void setSupportPhone(String supportPhone) { this.supportPhone = supportPhone; }

    public String getSupportEmail() { return supportEmail; }
    public void setSupportEmail(String supportEmail) { this.supportEmail = supportEmail; }

    public String getSupportHours() { return supportHours; }
    public void setSupportHours(String supportHours) { this.supportHours = supportHours; }

    public String getRazorpayTestKeyId() { return razorpayTestKeyId; }
    public void setRazorpayTestKeyId(String razorpayTestKeyId) { this.razorpayTestKeyId = razorpayTestKeyId; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
