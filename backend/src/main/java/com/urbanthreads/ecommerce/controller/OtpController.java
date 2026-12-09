package com.urbanthreads.ecommerce.controller;

import com.urbanthreads.ecommerce.service.OtpService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/otp")
public class OtpController {

    private final OtpService otpService;

    public OtpController(OtpService otpService) {
        this.otpService = otpService;
    }

    @GetMapping("/status")
    public ResponseEntity<?> getStatus(@RequestParam(required = false) String email,
                                       Authentication authentication) {
        return ResponseEntity.ok(otpService.getStatus(authentication.getName(), email));
    }

    @PostMapping("/send")
    public ResponseEntity<?> sendOtp(@RequestBody(required = false) Map<String, String> payload,
                                     Authentication authentication) {
        try {
            String email = payload != null ? payload.get("email") : null;
            return ResponseEntity.ok(otpService.sendOtp(authentication.getName(), email));
        } catch (OtpService.EmailSetupPendingException e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", e.getMessage(), "setupPending", true));
        } catch (OtpService.OtpRuleException e) {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("error", e.getMessage());
            if (e.getRetryAfterSeconds() > 0) {
                body.put("retryAfterSeconds", e.getRetryAfterSeconds());
            }
            return ResponseEntity.status(e.getStatusCode()).body(body);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            String detail = (e.getMessage() != null && !e.getMessage().isBlank())
                    ? e.getMessage()
                    : "Please check EMAIL_HOST, EMAIL_PORT, EMAIL_USER, EMAIL_PASS or EMAIL_API_KEY, and EMAIL_FROM.";
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(Map.of("error", "Unable to send OTP email: " + detail));
        }
    }

    @PostMapping("/verify")
    public ResponseEntity<?> verifyOtp(@RequestBody(required = false) Map<String, String> payload,
                                       Authentication authentication) {
        try {
            String email = payload != null ? payload.get("email") : null;
            String otp = payload != null ? payload.get("otp") : null;
            return ResponseEntity.ok(otpService.verifyOtp(authentication.getName(), email, otp));
        } catch (OtpService.OtpRuleException e) {
            return ResponseEntity.status(e.getStatusCode()).body(Map.of("error", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        }
    }
}
