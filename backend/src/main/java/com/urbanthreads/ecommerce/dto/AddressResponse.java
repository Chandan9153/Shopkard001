package com.urbanthreads.ecommerce.dto;

import java.time.LocalDateTime;

public class AddressResponse {
    private Long id;
    private String label;
    private String fullName;
    private String phone;
    private String pinCode;
    private String area;
    private String district;
    private String state;
    private String country;
    private String fullAddress;
    private boolean isDefault;
    private LocalDateTime updatedAt;

    public AddressResponse() {}

    public AddressResponse(Long id, String label, String fullName, String phone, String pinCode,
                           String area, String district, String state, String country,
                           String fullAddress, boolean isDefault, LocalDateTime updatedAt) {
        this.id = id;
        this.label = label;
        this.fullName = fullName;
        this.phone = phone;
        this.pinCode = pinCode;
        this.area = area;
        this.district = district;
        this.state = state;
        this.country = country;
        this.fullAddress = fullAddress;
        this.isDefault = isDefault;
        this.updatedAt = updatedAt;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getPinCode() { return pinCode; }
    public void setPinCode(String pinCode) { this.pinCode = pinCode; }

    public String getArea() { return area; }
    public void setArea(String area) { this.area = area; }

    public String getDistrict() { return district; }
    public void setDistrict(String district) { this.district = district; }

    public String getState() { return state; }
    public void setState(String state) { this.state = state; }

    public String getCountry() { return country; }
    public void setCountry(String country) { this.country = country; }

    public String getFullAddress() { return fullAddress; }
    public void setFullAddress(String fullAddress) { this.fullAddress = fullAddress; }

    public boolean isDefault() { return isDefault; }
    public void setDefault(boolean aDefault) { isDefault = aDefault; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
