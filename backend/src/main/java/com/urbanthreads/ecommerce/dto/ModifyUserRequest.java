package com.urbanthreads.ecommerce.dto;

import jakarta.validation.constraints.NotNull;

public class ModifyUserRequest {

    @NotNull(message = "User ID is required")
    private Long userId;

    private String username;
    private String email;
    private String role; // "ADMIN" or "CUSTOMER"

    public ModifyUserRequest() {}

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
}
