package com.urbanthreads.ecommerce.controller;

import com.urbanthreads.ecommerce.dto.AuthResponse;
import com.urbanthreads.ecommerce.dto.LoginRequest;
import com.urbanthreads.ecommerce.dto.RegisterRequest;
import com.urbanthreads.ecommerce.dto.UserResponse;
import com.urbanthreads.ecommerce.service.AuthService;
import com.urbanthreads.ecommerce.service.OtpService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
public class AuthController {

    private final AuthService authService;
    private final OtpService otpService;

    @Value("${app.cookie.secure:false}")
    private boolean cookieSecure;

    @Value("${app.cookie.same-site:Lax}")
    private String cookieSameSite;

    public AuthController(AuthService authService, OtpService otpService) {
        this.authService = authService;
        this.otpService = otpService;
    }

    @PostMapping("/api/users/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest request, HttpServletResponse httpResponse) {
        try {
            UserResponse response = authService.register(request);
            // Automatically log in newly registered user by issuing authToken cookie
            String token = authService.issueTokenForUsername(response.getUsername());
            httpResponse.addHeader("Set-Cookie", buildAuthCookie(token, 2 * 60 * 60).toString());
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/api/auth/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request, HttpServletResponse response) {
        try {
            String token = authService.login(request);
            UserResponse user = authService.getUserResponseByIdentifier(request.getUsername());

            response.addHeader("Set-Cookie", buildAuthCookie(token, 2 * 60 * 60).toString());

            return ResponseEntity.ok(new AuthResponse(
                    user.getUsername(),
                    user.getRole(),
                    "Login successful"
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        }
    }

    private ResponseCookie buildAuthCookie(String value, long maxAgeSeconds) {
        return ResponseCookie.from("authToken", value)
                .httpOnly(true)
                .secure(cookieSecure)
                .path("/")
                .maxAge(maxAgeSeconds)
                .sameSite(cookieSameSite)
                .build();
    }

    @PostMapping("/api/auth/logout")
    public ResponseEntity<?> logout(HttpServletRequest request, HttpServletResponse response) {
        String token = null;
        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if ("authToken".equals(cookie.getName())) {
                    token = cookie.getValue();
                    break;
                }
            }
        }
        if (token == null) {
            String authHeader = request.getHeader("Authorization");
            if (authHeader != null && authHeader.startsWith("Bearer ")) {
                token = authHeader.substring(7);
            }
        }

        // Delete token from database
        authService.logout(token);

        // Clear authToken cookie
        response.addHeader("Set-Cookie", buildAuthCookie("", 0).toString());

        return ResponseEntity.ok(Map.of("message", "Logged out successfully"));
    }

    @GetMapping("/api/auth/me")
    public ResponseEntity<?> getCurrentUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Not authenticated"));
        }
        try {
            UserResponse user = authService.getCurrentUser(authentication.getName());
            return ResponseEntity.ok(user);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Session expired or invalid"));
        }
    }

    @PostMapping("/api/auth/change-password")
    public ResponseEntity<?> changePassword(@RequestBody(required = false) Map<String, String> payload,
                                            Authentication authentication,
                                            HttpServletResponse httpResponse) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Please sign in first"));
        }
        try {
            String currentPassword = payload != null ? payload.get("currentPassword") : null;
            String newPassword = payload != null ? payload.get("newPassword") : null;
            String freshToken = authService.changePassword(authentication.getName(), currentPassword, newPassword);
            httpResponse.addHeader("Set-Cookie", buildAuthCookie(freshToken, 2 * 60 * 60).toString());
            return ResponseEntity.ok(Map.of("message", "Password updated successfully"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/api/auth/forgot-password/send-otp")
    public ResponseEntity<?> sendForgotPasswordOtp(@RequestBody(required = false) Map<String, String> payload) {
        try {
            String identifier = payload != null ? payload.get("identifier") : null;
            return ResponseEntity.ok(otpService.sendPasswordResetOtp(identifier));
        } catch (OtpService.EmailSetupPendingException e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("error", e.getMessage()));
        } catch (OtpService.OtpRuleException e) {
            return ResponseEntity.status(e.getStatusCode()).body(Map.of("error", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", "Unable to send reset code right now"));
        }
    }

    @PostMapping("/api/auth/forgot-password/reset")
    public ResponseEntity<?> resetForgotPassword(@RequestBody(required = false) Map<String, String> payload) {
        try {
            String identifier = payload != null ? payload.get("identifier") : null;
            String otp = payload != null ? payload.get("otp") : null;
            String newPassword = payload != null ? payload.get("newPassword") : null;
            otpService.verifyPasswordResetOtpAndResetPassword(identifier, otp, newPassword);
            return ResponseEntity.ok(Map.of("message", "New password created! Please sign in with your new password."));
        } catch (OtpService.OtpRuleException e) {
            return ResponseEntity.status(e.getStatusCode()).body(Map.of("error", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        }
    }
}
