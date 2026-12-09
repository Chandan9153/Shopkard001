package com.urbanthreads.ecommerce.controller;

import com.urbanthreads.ecommerce.dto.CheckoutRequest;
import com.urbanthreads.ecommerce.dto.CreatePaymentResponse;
import com.urbanthreads.ecommerce.dto.VerifyPaymentRequest;
import com.urbanthreads.ecommerce.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/payment")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/create")
    public ResponseEntity<?> createPayment(@RequestBody(required = false) CheckoutRequest request,
                                           Authentication authentication) {
        try {
            CreatePaymentResponse response = paymentService.createPayment(authentication.getName(), request);
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/cod")
    public ResponseEntity<?> placeCodOrder(@RequestBody(required = false) CheckoutRequest request,
                                           Authentication authentication) {
        try {
            return ResponseEntity.ok(paymentService.placeCodOrder(authentication.getName(), request));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/verify")
    public ResponseEntity<?> verifyPayment(@Valid @RequestBody VerifyPaymentRequest request, Authentication authentication) {
        try {
            Map<String, Object> result = paymentService.verifyPaymentAndReturnDetails(authentication.getName(), request);
            if (result != null) {
                return ResponseEntity.ok(result);
            } else {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", "Payment verification failed"));
            }
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        }
    }
}
