package com.urbanthreads.ecommerce.controller;

import com.urbanthreads.ecommerce.dto.OrderResponse;
import com.urbanthreads.ecommerce.service.OrderService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public ResponseEntity<List<OrderResponse>> getOrders(Authentication authentication) {
        List<OrderResponse> orders = orderService.getCustomerOrders(authentication.getName());
        return ResponseEntity.ok(orders);
    }

    @GetMapping("/{orderId}/slip")
    public ResponseEntity<?> downloadPaymentSlip(@PathVariable String orderId, Authentication authentication) {
        try {
            byte[] pdf = orderService.generateSlipPdfForUser(authentication.getName(), orderId);
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_PDF);
            headers.setContentDisposition(ContentDisposition.attachment()
                    .filename("ShopKart-Slip-" + orderId + ".pdf")
                    .build());
            return new ResponseEntity<>(pdf, headers, HttpStatus.OK);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/{orderId}/resend-slip")
    public ResponseEntity<?> resendPaymentSlip(@PathVariable String orderId, Authentication authentication) {
        try {
            Map<String, Object> res = orderService.resendSlipForUser(authentication.getName(), orderId);
            if ("FAILED".equals(res.get("slipEmailStatus"))) {
                return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(res);
            }
            return ResponseEntity.ok(res);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/{orderId}/cancel")
    public ResponseEntity<?> cancelOrder(@PathVariable String orderId, Authentication authentication) {
        try {
            return ResponseEntity.ok(orderService.cancelOrderForUser(authentication.getName(), orderId));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        }
    }
}
