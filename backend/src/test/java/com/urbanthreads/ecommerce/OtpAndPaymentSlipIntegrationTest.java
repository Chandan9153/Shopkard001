package com.urbanthreads.ecommerce;

import com.urbanthreads.ecommerce.dto.AddToCartRequest;
import com.urbanthreads.ecommerce.dto.LoginRequest;
import com.urbanthreads.ecommerce.dto.VerifyPaymentRequest;
import com.urbanthreads.ecommerce.entity.CheckoutOtp;
import com.urbanthreads.ecommerce.entity.Order;
import com.urbanthreads.ecommerce.entity.OrderStatus;
import com.urbanthreads.ecommerce.repository.CheckoutOtpRepository;
import com.urbanthreads.ecommerce.repository.OrderRepository;
import com.urbanthreads.ecommerce.service.*;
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

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.util.List;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:shopkart_otp_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "razorpay.key.id=rzp_test_placeholder_id",
        "razorpay.key.secret=rzp_test_placeholder_secret"
})
class OtpAndPaymentSlipIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private OtpService otpService;
    @Autowired private CartService cartService;
    @Autowired private PaymentService paymentService;
    @Autowired private OrderService orderService;
    @Autowired private AuthService authService;
    @Autowired private CheckoutOtpRepository otpRepository;
    @Autowired private OrderRepository orderRepository;

    @MockBean private EmailTransport emailTransport;

    @BeforeEach
    void setup() {
        reset(emailTransport);
        when(emailTransport.isConfigured()).thenReturn(true);
        otpRepository.deleteAll();
    }

    private String captureSentOtp(String email) {
        ArgumentCaptor<String> htmlCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailTransport, atLeastOnce()).sendMail(eq(email), contains("Verification Code"), htmlCaptor.capture(), isNull(), isNull());
        List<String> allHtml = htmlCaptor.getAllValues();
        String latestHtml = allHtml.get(allHtml.size() - 1);
        Matcher m = Pattern.compile(">(\\d{6})<").matcher(latestHtml);
        assertTrue(m.find(), "Email HTML should contain a 6-digit OTP");
        return m.group(1);
    }

    private void addItemToCustomerCart(String size, int qty) {
        cartService.removeFromCart("customer", 1L, size);
        AddToCartRequest req = new AddToCartRequest();
        req.setProductId(1L);
        req.setQuantity(qty);
        req.setSize(size);
        cartService.addToCart("customer", req);
    }

    @Test
    void test1_correctOtp_hashedInDbAndNotExposed() {
        String email = "buyer1@shopkart.com";
        Map<String, Object> sendRes = otpService.sendOtp("customer", email);
        assertEquals("OTP sent", sendRes.get("message"));
        assertFalse(sendRes.containsKey("otp"));

        String plainOtp = captureSentOtp(email);
        CheckoutOtp stored = otpRepository.findTopByUserIdAndEmailAndUsedFalseOrderByCreatedAtDesc(2L, email).orElseThrow();
        assertNotEquals(plainOtp, stored.getOtpHash());
        assertTrue(stored.getOtpHash().startsWith("$2"));

        Map<String, Object> verifyRes = otpService.verifyOtp("customer", email, plainOtp);
        assertEquals(true, verifyRes.get("verified"));
        assertEquals("OTP verified", verifyRes.get("message"));
    }

    @Test
    void test2_wrongOtp_andMax3AttemptsLock() {
        String email = "buyer2@shopkart.com";
        otpService.sendOtp("customer", email);
        String plainOtp = captureSentOtp(email);
        String wrongOtp = plainOtp.equals("000000") ? "111111" : "000000";

        OtpService.OtpRuleException ex1 = assertThrows(OtpService.OtpRuleException.class,
                () -> otpService.verifyOtp("customer", email, wrongOtp));
        assertEquals("Wrong OTP", ex1.getMessage());

        assertThrows(OtpService.OtpRuleException.class,
                () -> otpService.verifyOtp("customer", email, wrongOtp));

        OtpService.OtpRuleException ex3 = assertThrows(OtpService.OtpRuleException.class,
                () -> otpService.verifyOtp("customer", email, wrongOtp));
        assertTrue(ex3.getMessage().contains("Maximum attempts"));

        // 4th attempt even with correct OTP must still be blocked
        OtpService.OtpRuleException ex4 = assertThrows(OtpService.OtpRuleException.class,
                () -> otpService.verifyOtp("customer", email, plainOtp));
        assertTrue(ex4.getMessage().contains("Maximum attempts"));
    }

    @Test
    void test3_expiredOtp_rejected() {
        String email = "buyer3@shopkart.com";
        otpService.sendOtp("customer", email);
        String plainOtp = captureSentOtp(email);

        CheckoutOtp stored = otpRepository.findTopByUserIdAndEmailAndUsedFalseOrderByCreatedAtDesc(2L, email).orElseThrow();
        stored.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        otpRepository.save(stored);

        OtpService.OtpRuleException ex = assertThrows(OtpService.OtpRuleException.class,
                () -> otpService.verifyOtp("customer", email, plainOtp));
        assertEquals("OTP expired", ex.getMessage());
    }

    @Test
    void test4_resendLimit_andPerEmailRateLimit() {
        String email = "buyer4@shopkart.com";
        otpService.sendOtp("customer", email);

        OtpService.OtpRuleException cooldownEx = assertThrows(OtpService.OtpRuleException.class,
                () -> otpService.sendOtp("customer", email));
        assertTrue(cooldownEx.getMessage().contains("Please wait to resend"));

        // Bypass 30s cooldown 4 more times to hit per-email rate limit of 5 sends in 15 min
        for (int i = 0; i < 4; i++) {
            CheckoutOtp latest = otpRepository.findTopByUserIdAndEmailAndUsedFalseOrderByCreatedAtDesc(2L, email).orElseThrow();
            latest.setLastSentAt(LocalDateTime.now().minusSeconds(40));
            otpRepository.save(latest);
            otpService.sendOtp("customer", email);
        }

        CheckoutOtp latest = otpRepository.findTopByUserIdAndEmailAndUsedFalseOrderByCreatedAtDesc(2L, email).orElseThrow();
        latest.setLastSentAt(LocalDateTime.now().minusSeconds(40));
        otpRepository.save(latest);

        OtpService.OtpRuleException rateEx = assertThrows(OtpService.OtpRuleException.class,
                () -> otpService.sendOtp("customer", email));
        assertTrue(rateEx.getMessage().contains("Too many OTP requests"));
    }

    @Test
    void test5_orderAllowedWithoutOtpVerification() {
        addItemToCustomerCart("L", 1);
        Map<String, Object> codRes = paymentService.placeCodOrder("customer", null, "nootp@shopkart.com");
        assertNotNull(codRes.get("orderId"));
        assertEquals("COD", codRes.get("paymentMethod"));

        addItemToCustomerCart("L", 1);
        var payRes = paymentService.createPayment("customer", null, "nootp@shopkart.com");
        assertNotNull(payRes.getRazorpayOrderId());
    }

    @Test
    void test6_codSlipEmail_markedPayAtDeliveryAndNotPaid() {
        String email = "codbuyer@shopkart.com";
        addItemToCustomerCart("XL", 1);
        otpService.sendOtp("customer", email);
        otpService.verifyOtp("customer", email, captureSentOtp(email));

        Map<String, Object> codRes = paymentService.placeCodOrder("customer", "SHOP10", email);
        String orderId = (String) codRes.get("orderId");
        assertEquals("COD", codRes.get("paymentMethod"));
        assertEquals("COD - Pay at Delivery", codRes.get("paymentStatus"));
        assertEquals("SENT", codRes.get("slipEmailStatus"));

        ArgumentCaptor<byte[]> pdfCaptor = ArgumentCaptor.forClass(byte[].class);
        verify(emailTransport).sendMail(eq(email), contains(orderId), contains("COD - Pay at Delivery"), pdfCaptor.capture(), eq("ShopKart-Slip-" + orderId + ".pdf"));
        String pdfText = new String(pdfCaptor.getValue(), StandardCharsets.US_ASCII);
        assertTrue(pdfText.startsWith("%PDF-1.4"));
        assertTrue(pdfText.contains("COD - Pay at Delivery"));
        assertFalse(pdfText.contains("Payment Status: Paid"));
        assertTrue(pdfText.contains("XL"));
        assertTrue(pdfText.contains("SHOP10"));
    }

    @Test
    void test7_and_8_paidSlipEmail_andPdfDownloadEndpoint() throws Exception {
        String email = "paidbuyer@shopkart.com";
        addItemToCustomerCart("M", 2);
        otpService.sendOtp("customer", email);
        otpService.verifyOtp("customer", email, captureSentOtp(email));

        var created = paymentService.createPayment("customer", null, email);
        VerifyPaymentRequest verifyReq = new VerifyPaymentRequest();
        verifyReq.setRazorpayOrderId(created.getRazorpayOrderId());
        verifyReq.setRazorpayPaymentId("pay_test_12345");
        verifyReq.setRazorpaySignature("sim_test_sig");

        Map<String, Object> verifyRes = paymentService.verifyPaymentAndReturnDetails("customer", verifyReq);
        String orderId = (String) verifyRes.get("orderId");
        assertEquals("Paid", verifyRes.get("paymentStatus"));
        assertEquals("SENT", verifyRes.get("slipEmailStatus"));

        ArgumentCaptor<byte[]> pdfCaptor = ArgumentCaptor.forClass(byte[].class);
        verify(emailTransport).sendMail(eq(email), contains(orderId), contains("Paid"), pdfCaptor.capture(), eq("ShopKart-Slip-" + orderId + ".pdf"));
        String pdfText = new String(pdfCaptor.getValue(), StandardCharsets.US_ASCII);
        assertTrue(pdfText.contains("Paid"));
        assertTrue(pdfText.contains("SHOPKART"));

        LoginRequest loginReq = new LoginRequest();
        loginReq.setUsername("customer");
        loginReq.setPassword("test-only-customer-password");
        String jwt = authService.login(loginReq);

        MvcResult dlResult = mockMvc.perform(get("/api/orders/" + orderId + "/slip")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("ShopKart-Slip-" + orderId + ".pdf")))
                .andReturn();

        byte[] downloaded = dlResult.getResponse().getContentAsByteArray();
        assertTrue(new String(downloaded, 0, 8, StandardCharsets.US_ASCII).startsWith("%PDF-1.4"));
    }

    @Test
    void test9_emailFailureOnOrder_keepsOrderSuccessfulAndSupportsRetry() {
        String email = "retrybuyer@shopkart.com";
        addItemToCustomerCart("S", 1);
        otpService.sendOtp("customer", email);
        otpService.verifyOtp("customer", email, captureSentOtp(email));

        // Fail ONLY on slip attachment email
        doThrow(new RuntimeException("SMTP timeout password=SuperSecret123"))
                .when(emailTransport).sendMail(eq(email), contains("Payment Slip"), anyString(), any(byte[].class), anyString());

        Map<String, Object> codRes = paymentService.placeCodOrder("customer", null, email);
        String orderId = (String) codRes.get("orderId");

        Order savedOrder = orderRepository.findById(orderId).orElseThrow();
        assertEquals(OrderStatus.SUCCESS, savedOrder.getStatus());
        assertEquals("FAILED", savedOrder.getSlipEmailStatus());
        assertNotNull(savedOrder.getSlipEmailError());
        assertFalse(savedOrder.getSlipEmailError().contains("SuperSecret123"));

        // Recover email transport and retry via Resend Slip
        doNothing().when(emailTransport).sendMail(eq(email), contains("Payment Slip"), anyString(), any(byte[].class), anyString());
        Map<String, Object> resendRes = orderService.resendSlipForUser("customer", orderId);
        assertEquals("SENT", resendRes.get("slipEmailStatus"));

        Order afterRetry = orderRepository.findById(orderId).orElseThrow();
        assertEquals("SENT", afterRetry.getSlipEmailStatus());
        assertNull(afterRetry.getSlipEmailError());
    }

    @Test
    void test10_dotEnvParserStripsQuotesAndCommentsCleanly() throws Exception {
        java.nio.file.Path tempEnv = java.nio.file.Files.createTempFile("shopkart-env-test", ".env");
        try {
            java.nio.file.Files.writeString(tempEnv,
                    "# comment line\n"
                    + "export EMAIL_HOST=\"smtp.gmail.com\"\n"
                    + "EMAIL_PORT=587 # default TLS port\n"
                    + "EMAIL_USER='sender@example.com'\n"
                    + "EMAIL_PASS=\"abcd efgh ijkl mnop\"\n"
                    + "EMAIL_FROM=sender@example.com\n");
            Map<String, String> parsed = DefaultEmailTransport.parseDotEnvFile(tempEnv);
            assertEquals("smtp.gmail.com", parsed.get("EMAIL_HOST"));
            assertEquals("587", parsed.get("EMAIL_PORT"));
            assertEquals("sender@example.com", parsed.get("EMAIL_USER"));
            assertEquals("abcd efgh ijkl mnop", parsed.get("EMAIL_PASS"));
            assertEquals("sender@example.com", parsed.get("EMAIL_FROM"));
        } finally {
            java.nio.file.Files.deleteIfExists(tempEnv);
        }
    }
}
