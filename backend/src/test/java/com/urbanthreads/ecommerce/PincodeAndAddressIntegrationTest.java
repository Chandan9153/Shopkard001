package com.urbanthreads.ecommerce;

import com.urbanthreads.ecommerce.dto.AddToCartRequest;
import com.urbanthreads.ecommerce.dto.LoginRequest;
import com.urbanthreads.ecommerce.entity.CheckoutOtp;
import com.urbanthreads.ecommerce.entity.Order;
import com.urbanthreads.ecommerce.entity.OrderStatus;
import com.urbanthreads.ecommerce.repository.CheckoutOtpRepository;
import com.urbanthreads.ecommerce.repository.OrderRepository;
import com.urbanthreads.ecommerce.repository.SavedAddressRepository;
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

import java.nio.charset.StandardCharsets;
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
        "spring.datasource.url=jdbc:h2:mem:shopkart_pin_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "app.email.from=noreply@shopkart.test"
})
class PincodeAndAddressIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private PincodeService pincodeService;
    @Autowired private CartService cartService;
    @Autowired private OtpService otpService;
    @Autowired private AuthService authService;
    @Autowired private OrderRepository orderRepository;
    @Autowired private CheckoutOtpRepository otpRepository;
    @Autowired private SavedAddressRepository savedAddressRepository;

    @MockBean private PincodeLookupClient pincodeLookupClient;
    @MockBean private EmailTransport emailTransport;

    private String customerJwt;

    @BeforeEach
    void setUp() {
        reset(pincodeLookupClient, emailTransport);
        pincodeService.clearCache();
        otpRepository.deleteAll();
        savedAddressRepository.deleteAll();
        when(emailTransport.isConfigured()).thenReturn(true);

        LoginRequest loginReq = new LoginRequest();
        loginReq.setUsername("customer");
        loginReq.setPassword("test-only-customer-password");
        customerJwt = authService.login(loginReq);
    }

    private void addItemToCustomerCart() {
        cartService.removeFromCart("customer", 1L, "M");
        AddToCartRequest req = new AddToCartRequest();
        req.setProductId(1L);
        req.setQuantity(1);
        req.setSize("M");
        cartService.addToCart("customer", req);
    }

    private void verifyCheckoutOtpForCustomer(String email) {
        otpService.sendOtp("customer", email);
        ArgumentCaptor<String> htmlCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailTransport, atLeastOnce()).sendMail(eq(email), contains("Verification Code"), htmlCaptor.capture(), isNull(), isNull());
        String html = htmlCaptor.getAllValues().get(htmlCaptor.getAllValues().size() - 1);
        Matcher m = Pattern.compile(">(\\d{6})<").matcher(html);
        assertTrue(m.find());
        otpService.verifyOtp("customer", email, m.group(1));
        CheckoutOtp latest = otpRepository.findTopByUserIdAndEmailAndUsedFalseOrderByCreatedAtDesc(2L, email).orElseThrow();
        assertTrue(latest.isVerified());
    }

    @Test
    void test1_560001FillsBengaluruKarnatakaWithAreasAndCache() throws Exception {
        String apiJson = """
                [{
                  "Message": "Number of pincode(s) found:3",
                  "Status": "Success",
                  "PostOffice": [
                    {"Name":"Bangalore ","District":"Bangalore","Block":"Bangalore North","Division":"Bangalore GPO","State":"Karnataka","Country":"India"},
                    {"Name":"Bangalore Bazaar","District":"Bangalore","Block":"Bangalore North","Division":"Bangalore East","State":"Karnataka","Country":"India"},
                    {"Name":"HighCourt","District":"Bangalore","Block":"Bangalore North","Division":"Bangalore East","State":"Karnataka","Country":"India"}
                  ]
                }]
                """;
        when(pincodeLookupClient.fetchPinJson("560001")).thenReturn(apiJson);

        mockMvc.perform(get("/api/pincode/560001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.district").value("Bengaluru"))
                .andExpect(jsonPath("$.state").value("Karnataka"))
                .andExpect(jsonPath("$.country").value("India"))
                .andExpect(jsonPath("$.cached").value(false))
                .andExpect(jsonPath("$.areas[0]").value("Bangalore"))
                .andExpect(jsonPath("$.areas[1]").value("Bangalore Bazaar"))
                .andExpect(jsonPath("$.areas[2]").value("HighCourt"));

        // Second lookup must hit cache and not invoke upstream client again
        mockMvc.perform(get("/api/pincode/560001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.district").value("Bengaluru"))
                .andExpect(jsonPath("$.state").value("Karnataka"))
                .andExpect(jsonPath("$.cached").value(true));

        verify(pincodeLookupClient, times(1)).fetchPinJson("560001");
    }

    @Test
    void test2_110001FillsNewDelhiDelhi() throws Exception {
        String apiJson = """
                [{
                  "Message": "Number of pincode(s) found:2",
                  "Status": "Success",
                  "PostOffice": [
                    {"Name":"Connaught Place","District":"Central Delhi","Block":"New Delhi","Division":"New Delhi Central","State":"Delhi","Country":"India"},
                    {"Name":"Sansad Marg","District":"Central Delhi","Block":"New Delhi","Division":"New Delhi Central","State":"Delhi","Country":"India"}
                  ]
                }]
                """;
        when(pincodeLookupClient.fetchPinJson("110001")).thenReturn(apiJson);

        mockMvc.perform(get("/api/pincode/110001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.district").value("New Delhi"))
                .andExpect(jsonPath("$.state").value("Delhi"))
                .andExpect(jsonPath("$.country").value("India"))
                .andExpect(jsonPath("$.areas[0]").value("Connaught Place"));
    }

    @Test
    void test3_wrongOrNonNumericPinShowsError() throws Exception {
        // Incomplete or non-numeric PIN blocked before upstream call
        mockMvc.perform(get("/api/pincode/12ab"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("INVALID"))
                .andExpect(jsonPath("$.message").value("Invalid PIN code. Please check and try again."));
        verifyNoInteractions(pincodeLookupClient);

        // Non-existent 6-digit PIN
        when(pincodeLookupClient.fetchPinJson("999999"))
                .thenReturn("[{\"Message\":\"No records found\",\"Status\":\"Error\",\"PostOffice\":null}]");

        mockMvc.perform(get("/api/pincode/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value("INVALID"))
                .andExpect(jsonPath("$.message").value("Invalid PIN code. Please check and try again."));
    }

    @Test
    void test4_lookupFailureAllowsManualEntryAndPlacesOrder() throws Exception {
        when(pincodeLookupClient.fetchPinJson("400001"))
                .thenThrow(new RuntimeException("Simulated network timeout"));

        mockMvc.perform(get("/api/pincode/400001"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value("UNAVAILABLE"))
                .andExpect(jsonPath("$.fallbackManual").value(true));

        addItemToCustomerCart();
        String email = "manualbuyer@shopkart.com";
        verifyCheckoutOtpForCustomer(email);

        String codPayload = """
                {
                  "email": "manualbuyer@shopkart.com",
                  "saveAddress": true,
                  "address": {
                    "fullName": "Asha Nair",
                    "phone": "9876543210",
                    "pinCode": "400001",
                    "area": "Fort",
                    "district": "Mumbai",
                    "state": "Maharashtra",
                    "country": "India",
                    "fullAddress": "14 Horniman Circle, Fort"
                  }
                }
                """;

        MvcResult orderRes = mockMvc.perform(post("/api/payment/cod")
                        .header("Authorization", "Bearer " + customerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(codPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shippingPinCode").value("400001"))
                .andExpect(jsonPath("$.shippingDistrict").value("Mumbai"))
                .andExpect(jsonPath("$.shippingState").value("Maharashtra"))
                .andReturn();

        String body = orderRes.getResponse().getContentAsString();
        String orderId = new org.json.JSONObject(body).getString("orderId");
        Order savedOrder = orderRepository.findById(orderId).orElseThrow();
        assertEquals(OrderStatus.SUCCESS, savedOrder.getStatus());
        assertEquals("400001", savedOrder.getShippingPinCode());
        assertEquals("Mumbai", savedOrder.getShippingDistrict());
        assertEquals("Maharashtra", savedOrder.getShippingState());
        assertFalse(savedAddressRepository.findByUser_UserIdOrderByIsDefaultDescUpdatedAtDesc(2L).isEmpty());
    }

    @Test
    void test5_savedAddressCrudAndOrderWithAutoFilledAddressAndSlipPdf() throws Exception {
        String saveAddrPayload = """
                {
                  "label": "Work",
                  "fullName": "Rahul Verma",
                  "phone": "9988776655",
                  "pinCode": "560001",
                  "area": "HighCourt",
                  "district": "Bengaluru",
                  "state": "Karnataka",
                  "country": "India",
                  "fullAddress": "42 Vidhana Veedhi, Tower B",
                  "isDefault": true
                }
                """;

        MvcResult createAddrRes = mockMvc.perform(post("/api/addresses")
                        .header("Authorization", "Bearer " + customerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(saveAddrPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pinCode").value("560001"))
                .andExpect(jsonPath("$.area").value("HighCourt"))
                .andExpect(jsonPath("$.district").value("Bengaluru"))
                .andExpect(jsonPath("$.state").value("Karnataka"))
                .andReturn();

        long addressId = new org.json.JSONObject(createAddrRes.getResponse().getContentAsString()).getLong("id");

        mockMvc.perform(get("/api/addresses").header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(addressId))
                .andExpect(jsonPath("$[0].fullAddress").value("42 Vidhana Veedhi, Tower B"));

        addItemToCustomerCart();
        String email = "pinbuyer@shopkart.com";
        verifyCheckoutOtpForCustomer(email);

        String codPayload = String.format("{\"email\":\"%s\",\"addressId\":%d}", email, addressId);
        MvcResult codRes = mockMvc.perform(post("/api/payment/cod")
                        .header("Authorization", "Bearer " + customerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(codPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shippingPinCode").value("560001"))
                .andExpect(jsonPath("$.shippingArea").value("HighCourt"))
                .andExpect(jsonPath("$.shippingDistrict").value("Bengaluru"))
                .andExpect(jsonPath("$.shippingState").value("Karnataka"))
                .andReturn();

        String orderId = new org.json.JSONObject(codRes.getResponse().getContentAsString()).getString("orderId");

        // Verify PDF slip includes the delivery address details
        MvcResult pdfRes = mockMvc.perform(get("/api/orders/" + orderId + "/slip")
                        .header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isOk())
                .andReturn();
        String pdfAscii = new String(pdfRes.getResponse().getContentAsByteArray(), StandardCharsets.US_ASCII);
        assertTrue(pdfAscii.contains("560001"));
        assertTrue(pdfAscii.contains("Bengaluru"));
        assertTrue(pdfAscii.contains("Karnataka"));
    }

    @Test
    void test6_orderRequiresValid10DigitMobileNumber() throws Exception {
        addItemToCustomerCart();
        String email = "mobilecheck@shopkart.com";
        verifyCheckoutOtpForCustomer(email);

        // Missing phone must be rejected with 400
        String missingPhonePayload = """
                {
                  "email": "mobilecheck@shopkart.com",
                  "address": {
                    "fullName": "Kiran Rao",
                    "pinCode": "560001",
                    "area": "HighCourt",
                    "district": "Bengaluru",
                    "state": "Karnataka",
                    "country": "India",
                    "fullAddress": "10 MG Road"
                  }
                }
                """;
        mockMvc.perform(post("/api/payment/cod")
                        .header("Authorization", "Bearer " + customerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(missingPhonePayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Valid 10-digit mobile number is required"));

        // Short phone (5 digits) must also be rejected
        String shortPhonePayload = missingPhonePayload.replace("\"pinCode\":", "\"phone\": \"98765\", \"pinCode\":");
        mockMvc.perform(post("/api/payment/cod")
                        .header("Authorization", "Bearer " + customerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(shortPhonePayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Valid 10-digit mobile number is required"));

        // Valid 10-digit phone (with +91 prefix) normalizes to 10 digits and succeeds
        String validPhonePayload = missingPhonePayload.replace("\"pinCode\":", "\"phone\": \"+91 9876543210\", \"pinCode\":");
        mockMvc.perform(post("/api/payment/cod")
                        .header("Authorization", "Bearer " + customerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validPhonePayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shippingPhone").value("9876543210"));
    }
}
