package com.urbanthreads.ecommerce.controller;

import com.urbanthreads.ecommerce.dto.AddProductRequest;
import com.urbanthreads.ecommerce.dto.BusinessReportResponse;
import com.urbanthreads.ecommerce.dto.ModifyUserRequest;
import com.urbanthreads.ecommerce.dto.UserResponse;
import com.urbanthreads.ecommerce.entity.Product;
import com.urbanthreads.ecommerce.service.AdminService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    private String actor(Authentication auth) {
        return auth != null ? auth.getName() : "admin";
    }

    // ---------- Products ----------

    @PostMapping("/products/add")
    public ResponseEntity<?> addProduct(@Valid @RequestBody AddProductRequest request, Authentication auth) {
        try {
            Product product = adminService.addProduct(request, actor(auth));
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                    "message", "Product added successfully",
                    "productId", product.getProductId(),
                    "name", product.getName()
            ));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        }
    }

    @DeleteMapping("/products/delete")
    public ResponseEntity<?> deleteProduct(@RequestParam Long productId, Authentication auth) {
        try {
            adminService.deleteProduct(productId, actor(auth));
            return ResponseEntity.ok(Map.of("message", "Product deleted successfully"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/products/{productId}/size-stock")
    public ResponseEntity<?> getProductSizeStock(@PathVariable Long productId) {
        try {
            return ResponseEntity.ok(Map.of("productId", productId, "sizeStock", adminService.getProductSizeStock(productId)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", e.getMessage()));
        }
    }

    @SuppressWarnings("unchecked")
    @PostMapping("/products/update-stock")
    public ResponseEntity<?> updateStock(@RequestBody Map<String, Object> payload, Authentication auth) {
        try {
            Long productId = Long.valueOf(payload.get("productId").toString());
            Integer stock = payload.get("stock") != null ? Integer.valueOf(payload.get("stock").toString()) : null;

            Map<String, Integer> sizeStockMap = null;
            Object rawMap = payload.get("sizeStock");
            if (rawMap instanceof Map<?, ?> mapObj && !mapObj.isEmpty()) {
                sizeStockMap = new LinkedHashMap<>();
                for (var entry : mapObj.entrySet()) {
                    sizeStockMap.put(String.valueOf(entry.getKey()), Integer.valueOf(String.valueOf(entry.getValue())));
                }
            }
            return ResponseEntity.ok(adminService.updateStock(productId, stock, sizeStockMap, actor(auth)));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        }
    }

    @PutMapping("/products/{productId}/price")
    public ResponseEntity<?> updatePrice(@PathVariable Long productId,
                                         @RequestBody Map<String, Object> payload,
                                         Authentication auth) {
        try {
            BigDecimal price = new BigDecimal(payload.get("price").toString());
            return ResponseEntity.ok(adminService.updateProductPrice(productId, price, actor(auth)));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        }
    }

    @PutMapping("/products/{productId}")
    public ResponseEntity<?> updateProduct(@PathVariable Long productId,
                                           @RequestBody Map<String, Object> payload,
                                           Authentication auth) {
        try {
            return ResponseEntity.ok(adminService.updateProduct(productId, payload, actor(auth)));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        }
    }

    // ---------- Users & Customers ----------

    @GetMapping("/user/getbyid")
    public ResponseEntity<?> getUserById(@RequestParam Long userId) {
        try {
            UserResponse user = adminService.getUserById(userId);
            return ResponseEntity.ok(user);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/user/modify")
    public ResponseEntity<?> modifyUser(@Valid @RequestBody ModifyUserRequest request) {
        try {
            UserResponse user = adminService.modifyUser(request);
            return ResponseEntity.ok(user);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/customers")
    public ResponseEntity<?> getCustomers() {
        return ResponseEntity.ok(adminService.getCustomersList());
    }

    @GetMapping("/customers/{userId}")
    public ResponseEntity<?> getCustomerDetail(@PathVariable Long userId) {
        try {
            return ResponseEntity.ok(adminService.getCustomerDetail(userId));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/customers/{userId}/reset-password")
    public ResponseEntity<?> resetCustomerPassword(@PathVariable Long userId,
                                                   @RequestBody(required = false) Map<String, Object> payload,
                                                   Authentication authentication) {
        try {
            String newPassword = payload != null && payload.get("newPassword") != null
                    ? String.valueOf(payload.get("newPassword"))
                    : null;
            boolean autoGenerate = payload != null && Boolean.TRUE.equals(payload.get("autoGenerate"));
            boolean sendEmail = payload != null && Boolean.TRUE.equals(payload.get("sendEmail"));
            return ResponseEntity.ok(adminService.resetCustomerPassword(
                    userId, newPassword, autoGenerate, sendEmail,
                    authentication != null ? authentication.getName() : "admin"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        }
    }

    // ---------- Dashboard Overview, Global Search & Categories ----------

    @GetMapping("/overview")
    public ResponseEntity<?> getDashboardOverview() {
        return ResponseEntity.ok(adminService.getDashboardOverview());
    }

    @GetMapping("/notifications")
    public ResponseEntity<?> getAdminNotifications() {
        return ResponseEntity.ok(adminService.getAdminNotifications());
    }

    @PutMapping("/notifications/{id}/read")
    public ResponseEntity<?> markNotificationRead(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(adminService.markNotificationRead(id));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", e.getMessage()));
        }
    }

    @PutMapping("/notifications/read-all")
    public ResponseEntity<?> markAllNotificationsRead() {
        return ResponseEntity.ok(adminService.markAllNotificationsRead());
    }

    @GetMapping("/search")
    public ResponseEntity<?> globalSearch(@RequestParam(required = false, defaultValue = "") String q) {
        return ResponseEntity.ok(adminService.globalSearch(q));
    }

    @GetMapping("/categories")
    public ResponseEntity<?> getCategories() {
        return ResponseEntity.ok(adminService.getAdminCategories());
    }

    @PostMapping("/categories")
    public ResponseEntity<?> createCategory(@RequestBody Map<String, String> payload, Authentication auth) {
        try {
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(adminService.createCategory(payload != null ? payload.get("categoryName") : null, actor(auth)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ---------- Orders, Invoices & Returns/Refunds ----------

    @GetMapping("/orders")
    public ResponseEntity<?> getAllOrders() {
        return ResponseEntity.ok(adminService.getAllOrders());
    }

    @GetMapping("/orders/{orderId}")
    public ResponseEntity<?> getOrderDetail(@PathVariable String orderId) {
        try {
            return ResponseEntity.ok(adminService.getOrderDetail(orderId));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", e.getMessage()));
        }
    }

    @PutMapping("/orders/{orderId}/status")
    public ResponseEntity<?> updateOrderStatus(@PathVariable String orderId,
                                               @RequestBody Map<String, String> payload,
                                               Authentication auth) {
        try {
            return ResponseEntity.ok(adminService.updateOrderFulfillmentStatus(
                    orderId, payload != null ? payload.get("status") : null, actor(auth)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PutMapping("/orders/{orderId}/return")
    public ResponseEntity<?> updateOrderReturn(@PathVariable String orderId,
                                               @RequestBody Map<String, Object> payload,
                                               Authentication auth) {
        try {
            String returnStatus = payload.get("returnStatus") != null ? payload.get("returnStatus").toString() : null;
            String returnReason = payload.get("returnReason") != null ? payload.get("returnReason").toString() : null;
            BigDecimal refundAmount = payload.get("refundAmount") != null && !payload.get("refundAmount").toString().isBlank()
                    ? new BigDecimal(payload.get("refundAmount").toString())
                    : null;
            return ResponseEntity.ok(adminService.updateOrderReturnRefund(
                    orderId, returnStatus, returnReason, refundAmount, actor(auth)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/orders/{orderId}/invoice")
    public ResponseEntity<?> downloadOrderInvoice(@PathVariable String orderId) {
        try {
            byte[] pdf = adminService.generateOrderInvoicePdf(orderId);
            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_PDF)
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"ShopKart-Invoice-" + orderId + ".pdf\"")
                    .body(pdf);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", e.getMessage()));
        }
    }

    // ---------- Reviews Moderation ----------

    @GetMapping("/reviews")
    public ResponseEntity<?> getReviews(@RequestParam(defaultValue = "true") boolean verifiedOnly) {
        return ResponseEntity.ok(adminService.getReviewsForModeration(verifiedOnly));
    }

    @PutMapping("/reviews/{reviewId}/visibility")
    public ResponseEntity<?> setReviewVisibility(@PathVariable Long reviewId,
                                                 @RequestBody Map<String, Boolean> payload,
                                                 Authentication auth) {
        try {
            boolean hidden = payload != null && Boolean.TRUE.equals(payload.get("hidden"));
            return ResponseEntity.ok(adminService.setReviewVisibility(reviewId, hidden, actor(auth)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ---------- Coupons ----------

    @GetMapping("/coupons")
    public ResponseEntity<?> listCoupons() {
        return ResponseEntity.ok(adminService.getAllCoupons());
    }

    @PostMapping("/coupons")
    public ResponseEntity<?> createCoupon(@RequestBody Map<String, Object> payload, Authentication auth) {
        try {
            return ResponseEntity.status(HttpStatus.CREATED).body(adminService.saveOrUpdateCoupon(null, payload, actor(auth)));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PutMapping("/coupons/{id}")
    public ResponseEntity<?> updateCoupon(@PathVariable Long id, @RequestBody Map<String, Object> payload, Authentication auth) {
        try {
            return ResponseEntity.ok(adminService.saveOrUpdateCoupon(id, payload, actor(auth)));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @DeleteMapping("/coupons/{id}")
    public ResponseEntity<?> deleteCoupon(@PathVariable Long id, Authentication auth) {
        try {
            adminService.deleteCoupon(id, actor(auth));
            return ResponseEntity.ok(Map.of("message", "Coupon deleted"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ---------- Help & Payments Settings (Test Mode Only) ----------

    @GetMapping("/settings")
    public ResponseEntity<?> getSettings() {
        return ResponseEntity.ok(adminService.getStoreSettingsPayload());
    }

    @PutMapping("/settings/help")
    public ResponseEntity<?> updateHelpSettings(@RequestBody Map<String, String> payload, Authentication auth) {
        return ResponseEntity.ok(adminService.updateHelpSettings(payload, actor(auth)));
    }

    @PutMapping("/settings/payments")
    public ResponseEntity<?> updatePaymentSettings(@RequestBody Map<String, String> payload, Authentication auth) {
        try {
            return ResponseEntity.ok(adminService.updatePaymentTestKey(payload, actor(auth)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ---------- Reports Export, Reports Log & Audit Log ----------

    @GetMapping("/reports/export")
    public ResponseEntity<?> exportReport(@RequestParam(defaultValue = "csv") String format,
                                          @RequestParam(defaultValue = "Store Overview") String scope,
                                          Authentication auth) {
        byte[] data = adminService.exportReportAndLog(format, scope, actor(auth));
        boolean isPdf = "pdf".equalsIgnoreCase(format);
        String ext = isPdf ? "pdf" : "csv";
        MediaType mediaType = isPdf ? MediaType.APPLICATION_PDF : MediaType.parseMediaType("text/csv; charset=UTF-8");
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"ShopKart-Report-" + LocalDate.now() + "." + ext + "\"")
                .body(data);
    }

    @GetMapping("/reports/logs")
    public ResponseEntity<?> getReportLogs() {
        return ResponseEntity.ok(adminService.getReportLogs());
    }

    @GetMapping("/audit-logs")
    public ResponseEntity<?> getAuditLogs() {
        return ResponseEntity.ok(adminService.getAuditLogs());
    }

    // ---------- Existing Period Business Analytics ----------

    @GetMapping("/business/daily")
    public ResponseEntity<BusinessReportResponse> getDailyReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        if (date == null) {
            date = LocalDate.now();
        }
        return ResponseEntity.ok(adminService.getDailyReport(date));
    }

    @GetMapping("/business/monthly")
    public ResponseEntity<BusinessReportResponse> getMonthlyReport(
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month) {
        LocalDate now = LocalDate.now();
        int y = year != null ? year : now.getYear();
        int m = month != null ? month : now.getMonthValue();
        return ResponseEntity.ok(adminService.getMonthlyReport(y, m));
    }

    @GetMapping("/business/yearly")
    public ResponseEntity<BusinessReportResponse> getYearlyReport(
            @RequestParam(required = false) Integer year) {
        int y = year != null ? year : LocalDate.now().getYear();
        return ResponseEntity.ok(adminService.getYearlyReport(y));
    }

    @GetMapping("/business/overall")
    public ResponseEntity<BusinessReportResponse> getOverallReport() {
        return ResponseEntity.ok(adminService.getOverallReport());
    }
}
