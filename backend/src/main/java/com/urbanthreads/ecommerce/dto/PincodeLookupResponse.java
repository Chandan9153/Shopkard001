package com.urbanthreads.ecommerce.dto;

import java.util.List;

public class PincodeLookupResponse {
    private String pinCode;
    private String status;
    private String message;
    private String district;
    private String state;
    private String country;
    private List<String> areas;
    private boolean cached;
    private boolean fallbackManual;

    public PincodeLookupResponse() {}

    public PincodeLookupResponse(String pinCode, String status, String message, String district,
                                 String state, String country, List<String> areas,
                                 boolean cached, boolean fallbackManual) {
        this.pinCode = pinCode;
        this.status = status;
        this.message = message;
        this.district = district;
        this.state = state;
        this.country = country;
        this.areas = areas;
        this.cached = cached;
        this.fallbackManual = fallbackManual;
    }

    public String getPinCode() { return pinCode; }
    public void setPinCode(String pinCode) { this.pinCode = pinCode; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getDistrict() { return district; }
    public void setDistrict(String district) { this.district = district; }

    public String getState() { return state; }
    public void setState(String state) { this.state = state; }

    public String getCountry() { return country; }
    public void setCountry(String country) { this.country = country; }

    public List<String> getAreas() { return areas; }
    public void setAreas(List<String> areas) { this.areas = areas; }

    public boolean isCached() { return cached; }
    public void setCached(boolean cached) { this.cached = cached; }

    public boolean isFallbackManual() { return fallbackManual; }
    public void setFallbackManual(boolean fallbackManual) { this.fallbackManual = fallbackManual; }
}
