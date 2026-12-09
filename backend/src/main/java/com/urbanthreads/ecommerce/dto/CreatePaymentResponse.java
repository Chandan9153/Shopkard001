package com.urbanthreads.ecommerce.dto;

public class CreatePaymentResponse {
    private String razorpayOrderId;
    private Long amount; // in paise
    private String currency;
    private String keyId;
    private String storeName;
    private boolean simulationMode;

    public CreatePaymentResponse() {}

    public CreatePaymentResponse(String razorpayOrderId, Long amount, String currency, String keyId, String storeName, boolean simulationMode) {
        this.razorpayOrderId = razorpayOrderId;
        this.amount = amount;
        this.currency = currency;
        this.keyId = keyId;
        this.storeName = storeName;
        this.simulationMode = simulationMode;
    }

    public String getRazorpayOrderId() { return razorpayOrderId; }
    public void setRazorpayOrderId(String razorpayOrderId) { this.razorpayOrderId = razorpayOrderId; }

    public Long getAmount() { return amount; }
    public void setAmount(Long amount) { this.amount = amount; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public String getKeyId() { return keyId; }
    public void setKeyId(String keyId) { this.keyId = keyId; }

    public String getStoreName() { return storeName; }
    public void setStoreName(String storeName) { this.storeName = storeName; }

    public boolean isSimulationMode() { return simulationMode; }
    public void setSimulationMode(boolean simulationMode) { this.simulationMode = simulationMode; }
}
