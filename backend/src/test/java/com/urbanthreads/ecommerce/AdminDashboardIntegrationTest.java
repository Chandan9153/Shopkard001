package com.urbanthreads.ecommerce;

import com.urbanthreads.ecommerce.dto.AddToCartRequest;
import com.urbanthreads.ecommerce.dto.LoginRequest;
import com.urbanthreads.ecommerce.entity.Product;
import com.urbanthreads.ecommerce.repository.*;
import com.urbanthreads.ecommerce.service.*;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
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
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:shopkart_admin_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "app.email.from=noreply@shopkart.test"
})
class AdminDashboardIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private AuthService authService;
    @Autowired private CartService cartService;
    @Autowired private OtpService otpService;
    @Autowired private PaymentService paymentService;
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
        cLogin.setPassword("customer123");
        customerJwt = authService.login(cLogin);

        LoginRequest aLogin = new LoginRequest();
        aLogin.setUsername("admin");
        aLogin.setPassword("admin123");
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
}
