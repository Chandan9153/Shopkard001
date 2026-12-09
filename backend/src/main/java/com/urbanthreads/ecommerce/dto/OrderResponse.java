package com.urbanthreads.ecommerce.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class OrderResponse {
    private String orderId;
    private LocalDateTime createdAt;
    private BigDecimal totalAmount;
    private BigDecimal subtotalAmount;
    private BigDecimal shippingAmount;
    private String status;
    private String paymentMethod;
    private String paymentStatus;
    private String customerEmail;
    private String couponCode;
    private BigDecimal discountAmount;
    private LocalDate estimatedDeliveryDate;
    private String slipEmailStatus;
    private String slipEmailError;
    private String shippingName;
    private String shippingPhone;
    private String shippingPinCode;
    private String shippingArea;
    private String shippingDistrict;
    private String shippingState;
    private String shippingCountry;
    private String shippingFullAddress;
    private String fulfillmentStatus;
    private String returnStatus;
    private String returnReason;
    private BigDecimal refundAmount;
    private List<OrderItemResponse> items;

    public OrderResponse() {}

    public OrderResponse(String orderId, LocalDateTime createdAt, BigDecimal totalAmount,
                         BigDecimal subtotalAmount, BigDecimal shippingAmount,
                         String status, String paymentMethod, String paymentStatus,
                         String customerEmail, String couponCode, BigDecimal discountAmount,
                         LocalDate estimatedDeliveryDate, String slipEmailStatus, String slipEmailError,
                         List<OrderItemResponse> items) {
        this.orderId = orderId;
        this.createdAt = createdAt;
        this.totalAmount = totalAmount;
        this.subtotalAmount = subtotalAmount;
        this.shippingAmount = shippingAmount;
        this.status = status;
        this.paymentMethod = paymentMethod;
        this.paymentStatus = paymentStatus;
        this.customerEmail = customerEmail;
        this.couponCode = couponCode;
        this.discountAmount = discountAmount;
        this.estimatedDeliveryDate = estimatedDeliveryDate;
        this.slipEmailStatus = slipEmailStatus;
        this.slipEmailError = slipEmailError;
        this.items = items;
    }

    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }

    public BigDecimal getSubtotalAmount() { return subtotalAmount; }
    public void setSubtotalAmount(BigDecimal subtotalAmount) { this.subtotalAmount = subtotalAmount; }

    public BigDecimal getShippingAmount() { return shippingAmount; }
    public void setShippingAmount(BigDecimal shippingAmount) { this.shippingAmount = shippingAmount; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }

    public String getPaymentStatus() { return paymentStatus; }
    public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }

    public String getCustomerEmail() { return customerEmail; }
    public void setCustomerEmail(String customerEmail) { this.customerEmail = customerEmail; }

    public String getCouponCode() { return couponCode; }
    public void setCouponCode(String couponCode) { this.couponCode = couponCode; }

    public BigDecimal getDiscountAmount() { return discountAmount; }
    public void setDiscountAmount(BigDecimal discountAmount) { this.discountAmount = discountAmount; }

    public LocalDate getEstimatedDeliveryDate() { return estimatedDeliveryDate; }
    public void setEstimatedDeliveryDate(LocalDate estimatedDeliveryDate) { this.estimatedDeliveryDate = estimatedDeliveryDate; }

    public String getSlipEmailStatus() { return slipEmailStatus; }
    public void setSlipEmailStatus(String slipEmailStatus) { this.slipEmailStatus = slipEmailStatus; }

    public String getSlipEmailError() { return slipEmailError; }
    public void setSlipEmailError(String slipEmailError) { this.slipEmailError = slipEmailError; }

    public String getShippingName() { return shippingName; }
    public void setShippingName(String shippingName) { this.shippingName = shippingName; }

    public String getShippingPhone() { return shippingPhone; }
    public void setShippingPhone(String shippingPhone) { this.shippingPhone = shippingPhone; }

    public String getShippingPinCode() { return shippingPinCode; }
    public void setShippingPinCode(String shippingPinCode) { this.shippingPinCode = shippingPinCode; }

    public String getShippingArea() { return shippingArea; }
    public void setShippingArea(String shippingArea) { this.shippingArea = shippingArea; }

    public String getShippingDistrict() { return shippingDistrict; }
    public void setShippingDistrict(String shippingDistrict) { this.shippingDistrict = shippingDistrict; }

    public String getShippingState() { return shippingState; }
    public void setShippingState(String shippingState) { this.shippingState = shippingState; }

    public String getShippingCountry() { return shippingCountry; }
    public void setShippingCountry(String shippingCountry) { this.shippingCountry = shippingCountry; }

    public String getShippingFullAddress() { return shippingFullAddress; }
    public void setShippingFullAddress(String shippingFullAddress) { this.shippingFullAddress = shippingFullAddress; }

    public String getFulfillmentStatus() { return fulfillmentStatus; }
    public void setFulfillmentStatus(String fulfillmentStatus) { this.fulfillmentStatus = fulfillmentStatus; }

    public String getReturnStatus() { return returnStatus; }
    public void setReturnStatus(String returnStatus) { this.returnStatus = returnStatus; }

    public String getReturnReason() { return returnReason; }
    public void setReturnReason(String returnReason) { this.returnReason = returnReason; }

    public BigDecimal getRefundAmount() { return refundAmount; }
    public void setRefundAmount(BigDecimal refundAmount) { this.refundAmount = refundAmount; }

    public List<OrderItemResponse> getItems() { return items; }
    public void setItems(List<OrderItemResponse> items) { this.items = items; }
}
