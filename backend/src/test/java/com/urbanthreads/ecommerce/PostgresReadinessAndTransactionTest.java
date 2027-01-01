package com.urbanthreads.ecommerce;

import com.urbanthreads.ecommerce.dto.AddToCartRequest;
import com.urbanthreads.ecommerce.dto.LoginRequest;
import com.urbanthreads.ecommerce.entity.Product;
import com.urbanthreads.ecommerce.entity.ProductSize;
import com.urbanthreads.ecommerce.repository.OrderRepository;
import com.urbanthreads.ecommerce.repository.PaymentRepository;
import com.urbanthreads.ecommerce.repository.ProductRepository;
import com.urbanthreads.ecommerce.repository.ProductSizeRepository;
import com.urbanthreads.ecommerce.service.AuthService;
import com.urbanthreads.ecommerce.service.CartService;
import com.urbanthreads.ecommerce.service.EmailTransport;
import com.urbanthreads.ecommerce.service.PaymentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:shopkart_tx_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "app.email.from=noreply@shopkart.test"
})
class PostgresReadinessAndTransactionTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private AuthService authService;
    @Autowired private CartService cartService;
    @Autowired private PaymentService paymentService;
    @Autowired private ProductRepository productRepository;
    @Autowired private ProductSizeRepository productSizeRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private PaymentRepository paymentRepository;

    @MockBean private EmailTransport emailTransport;

    private String adminJwt;

    @BeforeEach
    void setup() {
        when(emailTransport.isConfigured()).thenReturn(true);
        LoginRequest aLogin = new LoginRequest();
        aLogin.setUsername("admin");
        aLogin.setPassword("test-only-admin-password");
        adminJwt = authService.login(aLogin);
    }

    @Test
    void healthDbEndpointReturnsUpWithoutSecrets() throws Exception {
        mockMvc.perform(get("/api/health/db"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.connected").value(true))
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.message").value("Database connected"));
    }

    @Test
    void editProductUpdatesDbAndSizeStock() throws Exception {
        mockMvc.perform(put("/admin/products/1")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Updated Oxford Shirt\",\"price\":1599.00,\"stock\":30}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated Oxford Shirt"))
                .andExpect(jsonPath("$.stock").value(30));

        Product reloaded = productRepository.findById(1L).orElseThrow();
        assertEquals("Updated Oxford Shirt", reloaded.getName());
        assertEquals(30, reloaded.getStock());
    }

    @Test
    void orderPlacementRollsBackWhenStockDropsBeforeCommit() {
        Product p2 = productRepository.findById(2L).orElseThrow();
        cartService.removeFromCart("customer", 2L, "M");
        AddToCartRequest cartReq = new AddToCartRequest();
        cartReq.setProductId(2L);
        cartReq.setSize("M");
        cartReq.setQuantity(2);
        cartService.addToCart("customer", cartReq);

        // Simulate concurrent stock depletion for size M before order completes
        ProductSize mRow = productSizeRepository.findByProduct_ProductIdAndSizeIgnoreCase(2L, "M").orElseThrow();
        int stockBefore = mRow.getStock();
        mRow.setStock(1);
        productSizeRepository.save(mRow);

        long ordersBefore = orderRepository.count();
        long paymentsBefore = paymentRepository.count();

        assertThrows(IllegalArgumentException.class,
                () -> paymentService.placeCodOrder("customer", null, "rollback@shopkart.test"));

        // Transaction must roll back completely
        assertEquals(ordersBefore, orderRepository.count());
        assertEquals(paymentsBefore, paymentRepository.count());

        // Restore size stock for test cleanliness
        mRow.setStock(stockBefore);
        productSizeRepository.save(mRow);
    }
}
