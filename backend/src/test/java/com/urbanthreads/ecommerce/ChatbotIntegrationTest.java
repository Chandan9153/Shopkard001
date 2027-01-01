package com.urbanthreads.ecommerce;

import com.urbanthreads.ecommerce.dto.AddToCartRequest;
import com.urbanthreads.ecommerce.dto.LoginRequest;
import com.urbanthreads.ecommerce.entity.CheckoutOtp;
import com.urbanthreads.ecommerce.repository.ChatMessageRepository;
import com.urbanthreads.ecommerce.repository.CheckoutOtpRepository;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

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
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:shopkart_chat_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "app.email.from=noreply@shopkart.test"
})
class ChatbotIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private AuthService authService;
    @Autowired private CartService cartService;
    @Autowired private OtpService otpService;
    @Autowired private PaymentService paymentService;
    @Autowired private CheckoutOtpRepository otpRepository;
    @Autowired private ChatMessageRepository chatMessageRepository;

    @MockBean private EmailTransport emailTransport;

    private String customerJwt;
    private String adminJwt;

    @BeforeEach
    void setup() {
        reset(emailTransport);
        when(emailTransport.isConfigured()).thenReturn(true);
        otpRepository.deleteAll();

        LoginRequest custLogin = new LoginRequest();
        custLogin.setUsername("customer");
        custLogin.setPassword("test-only-customer-password");
        customerJwt = authService.login(custLogin);

        LoginRequest adminLogin = new LoginRequest();
        adminLogin.setUsername("admin");
        adminLogin.setPassword("test-only-admin-password");
        adminJwt = authService.login(adminLogin);
    }

    @Test
    void test1_showShirtsUnder1500ReturnsMatchingShirts() throws Exception {
        MvcResult res = mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Show shirts under 1500\",\"sessionKey\":\"sess-shirts\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intent").value("PRODUCT_SEARCH"))
                .andExpect(jsonPath("$.unanswered").value(false))
                .andReturn();

        JSONObject body = new JSONObject(res.getResponse().getContentAsString());
        JSONArray products = body.getJSONArray("products");
        assertTrue(products.length() > 0, "Should return shirts priced <= 1500");

        for (int i = 0; i < products.length(); i++) {
            JSONObject item = products.getJSONObject(i);
            assertTrue(item.getDouble("price") <= 1500.00, "Price should be <= 1500");
            String combined = (item.getString("name") + " " + item.getString("description")).toLowerCase();
            assertTrue(combined.contains("shirt"), "Item must be a shirt: " + item.getString("name"));
            assertTrue(item.getJSONArray("imageUrls").length() > 0, "Product photo URL must be present");
        }
    }

    @Test
    void test2_trackOrderWithoutLoginAsksToLogin() throws Exception {
        MvcResult res = mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Track my order\",\"sessionKey\":\"sess-guest\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intent").value("ORDER_TRACKING"))
                .andExpect(jsonPath("$.requiresLogin").value(true))
                .andExpect(jsonPath("$.reply").value("Please login to track your order."))
                .andReturn();

        String bodyLower = res.getResponse().getContentAsString().toLowerCase();
        assertFalse(bodyLower.contains("enter your password"));
        assertFalse(bodyLower.contains("enter otp"));
    }

    @Test
    void test3_trackOrderAfterLoginReturnsLatestOrderStatus() throws Exception {
        // Place a verified COD order for customer
        cartService.removeFromCart("customer", 1L, "M");
        AddToCartRequest cartReq = new AddToCartRequest();
        cartReq.setProductId(1L);
        cartReq.setQuantity(1);
        cartReq.setSize("M");
        cartService.addToCart("customer", cartReq);

        String email = "chatbuyer@shopkart.com";
        otpService.sendOtp("customer", email);
        ArgumentCaptor<String> htmlCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailTransport).sendMail(eq(email), contains("Verification Code"), htmlCaptor.capture(), isNull(), isNull());
        Matcher m = Pattern.compile(">(\\d{6})<").matcher(htmlCaptor.getValue());
        assertTrue(m.find());
        otpService.verifyOtp("customer", email, m.group(1));

        var orderRes = paymentService.placeCodOrder("customer", null, email);
        String orderId = (String) orderRes.get("orderId");

        mockMvc.perform(post("/api/chat")
                        .header("Authorization", "Bearer " + customerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Track my order\",\"sessionKey\":\"sess-auth-track\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intent").value("ORDER_TRACKING"))
                .andExpect(jsonPath("$.requiresLogin").value(false))
                .andExpect(jsonPath("$.reply").value(org.hamcrest.Matchers.containsString(orderId)));
    }

    @Test
    void test4_returnPolicyQuestionReturnsFaqAnswer() throws Exception {
        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"What is your return policy?\",\"sessionKey\":\"sess-return\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intent").value("RETURN_REFUND"))
                .andExpect(jsonPath("$.unanswered").value(false))
                .andExpect(jsonPath("$.reply").value(org.hamcrest.Matchers.containsString("7-day")));
    }

    @Test
    void test5_unknownQuestionSavedAsUnansweredAndAdminCanAddFaq() throws Exception {
        String unknownQuestion = "Do you have gift wrapping for birthdays?";
        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"" + unknownQuestion + "\",\"sessionKey\":\"sess-unknown\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intent").value("UNKNOWN"))
                .andExpect(jsonPath("$.unanswered").value(true))
                .andExpect(jsonPath("$.supportOptions[0]").value(org.hamcrest.Matchers.containsString("support@shopkart.com")));

        MvcResult adminOverviewRes = mockMvc.perform(get("/admin/chat/overview")
                        .header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unansweredMessages[0].userMessage").value(unknownQuestion))
                .andReturn();

        long msgId = new JSONObject(adminOverviewRes.getResponse().getContentAsString())
                .getJSONArray("unansweredMessages").getJSONObject(0).getLong("id");

        // Admin resolves unanswered question and creates a new FAQ
        mockMvc.perform(put("/admin/chat/unanswered/" + msgId + "/resolve")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"Do you offer gift wrapping?\",\"answer\":\"Yes! Select gift wrap notes during checkout for Rs. 49.\",\"keywords\":\"gift,gift wrap,wrapping,birthday\",\"category\":\"CUSTOM\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdFaqId").exists());

        // Subsequent user asking the same question gets the new FAQ answer
        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Can I add birthday gift wrap?\",\"sessionKey\":\"sess-unknown-2\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unanswered").value(false))
                .andExpect(jsonPath("$.reply").value(org.hamcrest.Matchers.containsString("gift wrap")));
    }

    @Test
    void test6_differentUsersIsolateChatSessions() throws Exception {
        MvcResult firstRes = mockMvc.perform(post("/api/chat")
                        .header("Authorization", "Bearer " + customerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Hi\",\"sessionKey\":\"shared-attempt-key\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessionKey").value("shared-attempt-key"))
                .andReturn();
        assertNotNull(firstRes.getResponse().getContentAsString());

        // Different user (or guest) reusing the same key must automatically receive a fresh isolated sessionKey
        MvcResult secondRes = mockMvc.perform(post("/api/chat")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Hi\",\"sessionKey\":\"shared-attempt-key\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String isolatedKey = new JSONObject(secondRes.getResponse().getContentAsString()).getString("sessionKey");
        assertNotEquals("shared-attempt-key", isolatedKey);
    }
}
