package com.urbanthreads.ecommerce;

import com.urbanthreads.ecommerce.dto.AddToCartRequest;
import com.urbanthreads.ecommerce.dto.LoginRequest;
import com.urbanthreads.ecommerce.entity.Product;
import com.urbanthreads.ecommerce.repository.*;
import com.urbanthreads.ecommerce.service.*;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.MethodName.class)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:shopkart_admin_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "app.email.from=noreply@shopkart.test"
})
class AdminDashboardIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private AuthService authService;
    @Autowired private CartService cartService;
    @Autowired private OtpService otpService;
    @Autowired private PaymentService paymentService;
    @Autowired private CouponService couponService;
    @Autowired private ProductRepository productRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private CheckoutOtpRepository otpRepository;
    @Autowired private AdminReportLogRepository reportLogRepository;
    @Autowired private AdminAuditLogRepository auditLogRepository;

    @MockBean private EmailTransport emailTransport;

    private String customerJwt;
    private String adminJwt;

    @BeforeEach
    void setup() {
        reset(emailTransport);
        when(emailTransport.isConfigured()).thenReturn(true);
        otpRepository.deleteAll();

        LoginRequest cLogin = new LoginRequest();
        cLogin.setUsername("customer");
        cLogin.setPassword("test-only-customer-password");
        customerJwt = authService.login(cLogin);

        LoginRequest aLogin = new LoginRequest();
        aLogin.setUsername("admin");
        aLogin.setPassword("test-only-admin-password");
        adminJwt = authService.login(aLogin);
    }

    private String placeVerifiedCodOrder(String email, Long productId, int qty, String size, String coupon) {
        cartService.removeFromCart("customer", productId, size);
        AddToCartRequest req = new AddToCartRequest();
        req.setProductId(productId);
        req.setQuantity(qty);
        req.setSize(size);
        cartService.addToCart("customer", req);

        otpService.sendOtp("customer", email);
        ArgumentCaptor<String> htmlCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailTransport, atLeastOnce()).sendMail(eq(email), contains("Verification Code"), htmlCaptor.capture(), isNull(), isNull());
        String html = htmlCaptor.getAllValues().get(htmlCaptor.getAllValues().size() - 1);
        Matcher m = Pattern.compile(">(\\d{6})<").matcher(html);
        assertTrue(m.find());
        otpService.verifyOtp("customer", email, m.group(1));

        var res = paymentService.placeCodOrder("customer", coupon, email);
        return (String) res.get("orderId");
    }

    @Test
    void test1_customerCannotAccessAdminEndpoints() throws Exception {
        mockMvc.perform(get("/admin/overview").header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/customers").header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/reports/export?format=csv").header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/admin/orders/ORD123/status").header("Authorization", "Bearer " + customerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"Shipped\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void test2_kpisCategoryStockMatchDbAndRankingAndOrderStatusSync() throws Exception {
        // Place real orders: 3 units of product #1 (using FIRST10!), 1 unit of product #2
        String ord1 = placeVerifiedCodOrder("admint1@shopkart.com", 1L, 3, "M", "FIRST10");
        // Verify FIRST10 rejects 2nd order for the same customer
        assertThrows(IllegalArgumentException.class,
                () -> placeVerifiedCodOrder("admint2@shopkart.com", 2L, 1, "L", "FIRST10"));
        placeVerifiedCodOrder("admint3@shopkart.com", 2L, 1, "L", null);

        MvcResult ovRes = mockMvc.perform(get("/admin/overview")
                        .header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andReturn();

        JSONObject ov = new JSONObject(ovRes.getResponse().getContentAsString());
        assertEquals(productRepository.count(), ov.getLong("totalSkus"));
        assertTrue(ov.getLong("totalSkus") >= 120);

        // Verify Category Stock total === Total Stock Items
        long totalStock = ov.getLong("totalStock");
        JSONObject catDist = ov.getJSONObject("categoryDistribution");
        long catSum = 0;
        Iterator<String> keys = catDist.keys();
        while (keys.hasNext()) {
            catSum += catDist.getLong(keys.next());
        }
        assertEquals(totalStock, catSum, "Sum of all category stocks must equal Total Stock Items");

        // Verify KPI values match DB orders
        assertTrue(ov.getLong("totalOrders") >= 2);
        assertTrue(ov.getDouble("totalSales") > 0);
        assertTrue(ov.getDouble("averageOrderValue") > 0);
        assertTrue(ov.getLong("totalCustomers") >= 1);

        // Verify Best Seller this month & Ranked Products order (most sold -> least sold)
        JSONObject bestSeller = ov.getJSONObject("bestSellingThisMonth");
        assertEquals(1L, bestSeller.getLong("id"));
        assertEquals(3L, bestSeller.getLong("unitsSold"));

        JSONArray ranked = ov.getJSONArray("rankedProducts");
        assertEquals(1L, ranked.getJSONObject(0).getLong("id"));
        assertEquals(3L, ranked.getJSONObject(0).getLong("totalSales"));
        assertTrue(ranked.getJSONObject(0).getLong("totalSales") >= ranked.getJSONObject(1).getLong("totalSales"));

        // Verify Day / Month / Year Max -> Min ranking breakdown
        JSONObject byPeriod = ov.getJSONObject("rankedProductsByPeriod");
        for (String period : new String[]{"day", "month", "year", "all"}) {
            JSONArray arr = byPeriod.getJSONArray(period);
            assertEquals(1L, arr.getJSONObject(0).getLong("id"));
            assertTrue(arr.getJSONObject(0).getLong("totalSales") >= arr.getJSONObject(1).getLong("totalSales"));
        }

        // Order status change updates Customer's My Orders
        mockMvc.perform(put("/admin/orders/" + ord1 + "/status")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"Shipped\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fulfillmentStatus").value("Shipped"));

        mockMvc.perform(get("/api/orders")
                        .header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.orderId=='" + ord1 + "')].fulfillmentStatus").value(org.hamcrest.Matchers.hasItem("Shipped")));

        // Global search & Customer Detail
        mockMvc.perform(get("/admin/search?q=" + ord1).header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orders[0].orderId").value(ord1));

        mockMvc.perform(get("/admin/customers/2").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("customer@urbanthreads.com"))
                .andExpect(jsonPath("$.totalOrders").isNumber())
                .andExpect(jsonPath("$.totalItemsPurchased").isNumber())
                .andExpect(jsonPath("$.averageOrderValue").isNumber())
                .andExpect(jsonPath("$.orders[0].items").isArray())
                .andExpect(jsonPath("$.cartItems").isArray())
                .andExpect(jsonPath("$.wishlistItems").isArray())
                .andExpect(jsonPath("$.reviews").isArray())
                .andExpect(jsonPath("$.chatMessages").isArray());
    }

    @Test
    void test3_restockSizeWiseUpdatesStockAndDownloadReportsLog() throws Exception {
        Product target = productRepository.findById(3L).orElseThrow();

        mockMvc.perform(post("/admin/products/update-stock")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":3,\"sizeStock\":{\"XS\":4,\"S\":8,\"M\":10,\"L\":6,\"XL\":4,\"XXL\":2}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stock").value(34));

        Product updated = productRepository.findById(3L).orElseThrow();
        assertEquals(34, updated.getStock());

        // Payments Test Mode Only rejects live keys and secrets
        mockMvc.perform(put("/admin/settings/payments")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razorpayTestKeyId\":\"rzp_live_blocked\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/admin/settings/payments")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razorpayTestKeyId\":\"rzp_test_verified_999\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.razorpayTestKeyId").value("rzp_test_verified_999"))
                .andExpect(jsonPath("$.livePaymentBlockedMessage").value("Live payment blocked until KYC is complete."));

        // Download CSV & PDF Reports and verify Reports Log + Audit Log
        MvcResult csvRes = mockMvc.perform(get("/admin/reports/export?format=csv")
                        .header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andReturn();
        String csvText = csvRes.getResponse().getContentAsString();
        assertTrue(csvText.contains("Total Sales"));
        assertTrue(csvText.contains("Total Stock Items"));

        MvcResult pdfRes = mockMvc.perform(get("/admin/reports/export?format=pdf")
                        .header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn();
        assertTrue(new String(pdfRes.getResponse().getContentAsByteArray(), 0, 8, StandardCharsets.US_ASCII).startsWith("%PDF-1.4"));

        mockMvc.perform(get("/admin/reports/logs").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].reportType").exists())
                .andExpect(jsonPath("$.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(2)));

        mockMvc.perform(get("/admin/audit-logs").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.actionType=='STOCK_CHANGE')]").exists());
    }

    @Test
    void test5_singleProductEndpointReturnsProductAnd404WhenMissing() throws Exception {
        Product first = productRepository.findAll().stream().findFirst().orElseThrow();
        mockMvc.perform(get("/api/products/" + first.getProductId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(first.getProductId()))
                .andExpect(jsonPath("$.name").value(first.getName()))
                .andExpect(jsonPath("$.highlights").isArray())
                .andExpect(jsonPath("$.specifications").isMap());

        mockMvc.perform(get("/api/products/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void test6_registerCaseInsensitiveLoginAndAdminCustomerResetPassword() throws Exception {
        MvcResult regRes = mockMvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ChandanKumar\",\"email\":\"Chandan.Test@ShopKart.com\",\"password\":\"Secret@123\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("ChandanKumar"))
                .andExpect(jsonPath("$.email").value("chandan.test@shopkart.com"))
                .andReturn();
        long newUserId = new JSONObject(regRes.getResponse().getContentAsString()).getLong("userId");

        // Login works with lowercase username, exact username, or uppercase email
        for (String identifier : new String[]{"chandankumar", "ChandanKumar", "CHANDAN.TEST@SHOPKART.COM"}) {
            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\":\"" + identifier + "\",\"password\":\"Secret@123\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.username").value("ChandanKumar"));
        }

        // Admin Customers & Customer Detail show user info & encrypted status without exposing password
        mockMvc.perform(get("/admin/customers").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.username=='ChandanKumar')].email").value("chandan.test@shopkart.com"));

        MvcResult detailRes = mockMvc.perform(get("/admin/customers/" + newUserId).header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("ChandanKumar"))
                .andExpect(jsonPath("$.email").value("chandan.test@shopkart.com"))
                .andExpect(jsonPath("$.passwordProtected").value(true))
                .andReturn();
        JSONObject detailJson = new JSONObject(detailRes.getResponse().getContentAsString());
        assertFalse(detailJson.has("password"));

        // Admin reset password allows login with new password and rejects old password
        mockMvc.perform(post("/admin/customers/" + newUserId + "/reset-password")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newPassword\":\"NewPass@456\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"chandankumar\",\"password\":\"Secret@123\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"chandankumar\",\"password\":\"NewPass@456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("ChandanKumar"));
    }

    @Test
    void test7_userChangePasswordAndSupportQueriesWithAdminReply() throws Exception {
        // Wrong current password rejected
        mockMvc.perform(post("/api/auth/change-password")
                        .header("Authorization", "Bearer " + customerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"wrongpass\",\"newPassword\":\"Updated@123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Current password is incorrect"));

        // Valid change password succeeds and rotates password
        mockMvc.perform(post("/api/auth/change-password")
                        .header("Authorization", "Bearer " + customerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"test-only-customer-password\",\"newPassword\":\"Updated@123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Password updated successfully"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"customer\",\"password\":\"Updated@123\"}"))
                .andExpect(status().isOk());

        // Restore original customer password cleanly
        LoginRequest newLogin = new LoginRequest();
        newLogin.setUsername("customer");
        newLogin.setPassword("Updated@123");
        String refreshedJwt = authService.login(newLogin);

        mockMvc.perform(post("/api/auth/change-password")
                        .header("Authorization", "Bearer " + refreshedJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Updated@123\",\"newPassword\":\"test-only-customer-password\"}"))
                .andExpect(status().isOk());

        // Customer submits a query/question to Admin
        LoginRequest finalLogin = new LoginRequest();
        finalLogin.setUsername("customer");
        finalLogin.setPassword("test-only-customer-password");
        String custToken = authService.login(finalLogin);

        MvcResult queryRes = mockMvc.perform(post("/api/support/queries")
                        .header("Authorization", "Bearer " + custToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"category\":\"Order Issue\",\"orderId\":\"ORD1001\",\"subject\":\"Need delivery update\",\"question\":\"When will my kurta order ship?\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.subject").value("Need delivery update"))
                .andReturn();
        long queryId = new JSONObject(queryRes.getResponse().getContentAsString()).getLong("id");

        // Customer cannot open admin queries list (403)
        mockMvc.perform(get("/admin/queries").header("Authorization", "Bearer " + custToken))
                .andExpect(status().isForbidden());

        // Admin views query & sends reply
        mockMvc.perform(get("/admin/queries").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(queryId));

        mockMvc.perform(put("/admin/queries/" + queryId + "/reply")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"adminReply\":\"Your order will ship today by 5 PM!\",\"status\":\"ANSWERED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ANSWERED"))
                .andExpect(jsonPath("$.adminReply").value("Your order will ship today by 5 PM!"));

        // Customer sees Admin reply in their history
        mockMvc.perform(get("/api/support/queries").header("Authorization", "Bearer " + custToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("ANSWERED"))
                .andExpect(jsonPath("$[0].adminReply").value("Your order will ship today by 5 PM!"));
    }

    @Test
    void test8_customerCanCancelPlacedOrderAndCannotCancelShippedOrder() throws Exception {
        int stockBefore = productRepository.findById(3L).orElseThrow().getStock();
        String cancelOrderId = placeVerifiedCodOrder("cancelcheck@shopkart.com", 3L, 2, "M", null);
        int stockAfterOrder = productRepository.findById(3L).orElseThrow().getStock();
        assertEquals(stockBefore - 2, stockAfterOrder);

        // Customer cancels Placed order
        mockMvc.perform(post("/api/orders/" + cancelOrderId + "/cancel")
                        .header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fulfillmentStatus").value("Cancelled"));

        assertEquals(stockBefore, productRepository.findById(3L).orElseThrow().getStock());

        // Double cancel rejected
        mockMvc.perform(post("/api/orders/" + cancelOrderId + "/cancel")
                        .header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isBadRequest());

        // Cannot cancel once Shipped
        String shippedOrderId = placeVerifiedCodOrder("shipcheck@shopkart.com", 3L, 1, "M", null);
        mockMvc.perform(put("/admin/orders/" + shippedOrderId + "/status")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"Shipped\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/orders/" + shippedOrderId + "/cancel")
                        .header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isBadRequest());
    }

    @Test
    void test9_tieredOrderCoupons500_1000_2000() throws Exception {
        // Under 500 rejected for ORDER10
        assertThrows(IllegalArgumentException.class,
                () -> couponService.evaluateCoupon("ORDER10", new java.math.BigDecimal("499")));

        // >= 500 -> ORDER10 gives 10% off
        var c10 = couponService.evaluateCoupon("ORDER10", new java.math.BigDecimal("600"));
        assertEquals(new java.math.BigDecimal("60.00"), c10.discountAmount());

        // < 1000 rejected for ORDER15; >= 1000 gives 15% off
        assertThrows(IllegalArgumentException.class,
                () -> couponService.evaluateCoupon("ORDER15", new java.math.BigDecimal("950")));
        var c15 = couponService.evaluateCoupon("ORDER15", new java.math.BigDecimal("1200"));
        assertEquals(new java.math.BigDecimal("180.00"), c15.discountAmount());

        // < 2000 rejected for ORDER20; >= 2000 gives 20% off
        assertThrows(IllegalArgumentException.class,
                () -> couponService.evaluateCoupon("ORDER20", new java.math.BigDecimal("1800")));
        var c20 = couponService.evaluateCoupon("ORDER20", new java.math.BigDecimal("2500"));
        assertEquals(new java.math.BigDecimal("500.00"), c20.discountAmount());
    }

    @Test
    void test9b_adminGeneratesTempPasswordToSendAndCustomerChangesToNewPassword() throws Exception {
        MvcResult custs = mockMvc.perform(get("/admin/customers").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andReturn();
        JSONArray arr = new JSONArray(custs.getResponse().getContentAsString());
        long targetUserId = -1L;
        for (int i = 0; i < arr.length(); i++) {
            if ("customer".equals(arr.getJSONObject(i).getString("username"))) {
                targetUserId = arr.getJSONObject(i).getLong("userId");
                break;
            }
        }
        assertTrue(targetUserId > 0);

        MvcResult issueRes = mockMvc.perform(post("/admin/customers/" + targetUserId + "/reset-password")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"autoGenerate\":true,\"sendEmail\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.temporaryPassword").exists())
                .andExpect(jsonPath("$.mustChangePassword").value(true))
                .andExpect(jsonPath("$.emailSent").value(true))
                .andReturn();

        String tempPw = new JSONObject(issueRes.getResponse().getContentAsString()).getString("temporaryPassword");
        assertTrue(tempPw.length() >= 8);

        // Customer logs in with temp password -> /api/auth/me reflects mustChangePassword = true
        LoginRequest tempLogin = new LoginRequest();
        tempLogin.setUsername("customer");
        tempLogin.setPassword(tempPw);
        String tempJwt = authService.login(tempLogin);

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + tempJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(true));

        // Customer sets their own new password -> clears mustChangePassword and restores test-only-customer-password cleanly
        mockMvc.perform(post("/api/auth/change-password")
                        .header("Authorization", "Bearer " + tempJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + tempPw + "\",\"newPassword\":\"test-only-customer-password\"}"))
                .andExpect(status().isOk());

        LoginRequest restoredLogin = new LoginRequest();
        restoredLogin.setUsername("customer");
        restoredLogin.setPassword("test-only-customer-password");
        String restoredJwt = authService.login(restoredLogin);
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + restoredJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(false));
    }

    @Test
    void test9c_userOrderSendsAdminNotificationAndAdminMarksRead() throws Exception {
        String notifiedOrderId = placeVerifiedCodOrder("notifbuyer@shopkart.com", 4L, 1, "M", null);

        // Customer blocked from admin notifications
        mockMvc.perform(get("/admin/notifications").header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isForbidden());

        // Admin receives live unread notification for the new order
        MvcResult notifRes = mockMvc.perform(get("/admin/notifications").header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount", org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.notifications[0].orderId").value(notifiedOrderId))
                .andExpect(jsonPath("$.notifications[0].customerUsername").value("customer"))
                .andExpect(jsonPath("$.notifications[0].readByAdmin").value(false))
                .andReturn();

        long notifId = new JSONObject(notifRes.getResponse().getContentAsString())
                .getJSONArray("notifications").getJSONObject(0).getLong("id");

        // Mark notification read
        mockMvc.perform(put("/admin/notifications/" + notifId + "/read")
                        .header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notifications[0].readByAdmin").value(true));
    }
}
