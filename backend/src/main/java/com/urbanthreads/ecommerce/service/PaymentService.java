package com.urbanthreads.ecommerce.service;

import com.urbanthreads.ecommerce.dto.CartResponse;
import com.urbanthreads.ecommerce.dto.CheckoutRequest;
import com.urbanthreads.ecommerce.dto.CreatePaymentResponse;
import com.urbanthreads.ecommerce.dto.VerifyPaymentRequest;
import com.urbanthreads.ecommerce.entity.*;
import com.urbanthreads.ecommerce.repository.AdminNotificationRepository;
import com.urbanthreads.ecommerce.repository.CartItemRepository;
import com.urbanthreads.ecommerce.repository.OrderItemRepository;
import com.urbanthreads.ecommerce.repository.OrderRepository;
import com.urbanthreads.ecommerce.repository.PaymentRepository;
import com.urbanthreads.ecommerce.repository.ProductRepository;
import com.urbanthreads.ecommerce.repository.StoreSettingsRepository;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);
    private static final String RAZORPAY_ORDERS_URL = "https://api.razorpay.com/v1/orders";

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final CartService cartService;
    private final AuthService authService;
    private final CouponService couponService;
    private final OtpService otpService;
    private final PaymentSlipPdfService paymentSlipPdfService;
    private final EmailService emailService;
    private final AddressService addressService;
    private final AdminNotificationRepository adminNotificationRepository;
    private final StoreSettingsRepository storeSettingsRepository;
    private final PaymentRepository paymentRepository;
    private final ProductSizeService productSizeService;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    @Value("${razorpay.key.id:rzp_test_placeholder_id}")
    private String keyId;

    @Value("${razorpay.key.secret:rzp_test_placeholder_secret}")
    private String keySecret;

    @Value("${app.store.name:ShopKart}")
    private String storeName;

    public PaymentService(OrderRepository orderRepository,
                          OrderItemRepository orderItemRepository,
                          CartItemRepository cartItemRepository,
                          ProductRepository productRepository,
                          CartService cartService,
                          AuthService authService,
                          CouponService couponService,
                          OtpService otpService,
                          PaymentSlipPdfService paymentSlipPdfService,
                          EmailService emailService,
                          AddressService addressService,
                          AdminNotificationRepository adminNotificationRepository,
                          StoreSettingsRepository storeSettingsRepository,
                          PaymentRepository paymentRepository,
                          ProductSizeService productSizeService) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
        this.cartService = cartService;
        this.authService = authService;
        this.couponService = couponService;
        this.otpService = otpService;
        this.paymentSlipPdfService = paymentSlipPdfService;
        this.emailService = emailService;
        this.addressService = addressService;
        this.adminNotificationRepository = adminNotificationRepository;
        this.storeSettingsRepository = storeSettingsRepository;
        this.paymentRepository = paymentRepository;
        this.productSizeService = productSizeService;
    }

    public boolean isRealRazorpayConfigured() {
        return keyId != null && !keyId.isBlank() && !keyId.contains("placeholder")
                && keySecret != null && !keySecret.isBlank() && !keySecret.contains("placeholder");
    }

    @Transactional
    public CreatePaymentResponse createPayment(String username, String couponCode, String requestedEmail) {
        CheckoutRequest req = new CheckoutRequest();
        req.setCouponCode(couponCode);
        req.setEmail(requestedEmail);
        return createPaymentInternal(username, req, false);
    }

    @Transactional
    public CreatePaymentResponse createPayment(String username, CheckoutRequest request) {
        return createPaymentInternal(username, request, true);
    }

    private CreatePaymentResponse createPaymentInternal(String username, CheckoutRequest request, boolean requireMobileNumber) {
        String couponCode = request != null ? request.getCouponCode() : null;
        String requestedEmail = request != null ? request.getEmail() : null;
        User user = authService.getUserByUsername(username);
        String orderEmail = resolveOrderEmail(requestedEmail, user);
        AddressService.ResolvedOrderAddress shippingAddr = addressService.resolveForOrder(
                user,
                request != null ? request.getAddressId() : null,
                request != null ? request.getAddress() : null,
                request != null && request.isSaveAddress()
        );
        String resolvedPhone = resolveOrderPhone(user, request, shippingAddr, requireMobileNumber);
        CheckoutPricing pricing = prepareCheckoutPricing(username, couponCode, user);

        long amountInPaise = pricing.finalTotal().multiply(BigDecimal.valueOf(100)).longValue();
        String orderId = generateOrderId();

        boolean realKeys = isRealRazorpayConfigured();
        String razorpayOrderId = realKeys
                ? createRazorpayRemoteOrder(amountInPaise, orderId)
                : "order_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);

        Order order = new Order();
        order.setOrderId(orderId);
        order.setUser(user);
        order.setCustomerEmail(orderEmail);
        applyOrderAddress(order, shippingAddr);
        if (resolvedPhone != null) {
            order.setShippingPhone(resolvedPhone);
        }
        order.setSubtotalAmount(pricing.subtotal());
        order.setShippingAmount(pricing.shipping());
        order.setTotalAmount(pricing.finalTotal());
        order.setStatus(OrderStatus.PENDING);
        order.setPaymentStatus("Pending");
        order.setRazorpayOrderId(razorpayOrderId);
        order.setPaymentMethod("RAZORPAY");
        order.setCouponCode(pricing.appliedCouponCode());
        order.setDiscountAmount(pricing.discountAmount());
        order.setEstimatedDeliveryDate(LocalDate.now().plusDays(4));
        order.setSlipEmailStatus("PENDING");
        orderRepository.save(order);

        recordPaymentEntry(order, user, "RAZORPAY", razorpayOrderId, null, pricing.finalTotal(), "PENDING", null);

        return new CreatePaymentResponse(razorpayOrderId, amountInPaise, "INR", keyId, storeName, !realKeys);
    }

    @Transactional
    public Map<String, Object> placeCodOrder(String username, String couponCode, String requestedEmail) {
        CheckoutRequest req = new CheckoutRequest();
        req.setCouponCode(couponCode);
        req.setEmail(requestedEmail);
        return placeCodOrderInternal(username, req, false);
    }

    @Transactional
    public Map<String, Object> placeCodOrder(String username, CheckoutRequest request) {
        return placeCodOrderInternal(username, request, true);
    }

    private Map<String, Object> placeCodOrderInternal(String username, CheckoutRequest request, boolean requireMobileNumber) {
        String couponCode = request != null ? request.getCouponCode() : null;
        String requestedEmail = request != null ? request.getEmail() : null;
        User user = authService.getUserByUsername(username);
        String orderEmail = resolveOrderEmail(requestedEmail, user);
        AddressService.ResolvedOrderAddress shippingAddr = addressService.resolveForOrder(
                user,
                request != null ? request.getAddressId() : null,
                request != null ? request.getAddress() : null,
                request != null && request.isSaveAddress()
        );
        String resolvedPhone = resolveOrderPhone(user, request, shippingAddr, requireMobileNumber);
        CheckoutPricing pricing = prepareCheckoutPricing(username, couponCode, user);
        String orderId = generateOrderId();

        Order order = new Order();
        order.setOrderId(orderId);
        order.setUser(user);
        order.setCustomerEmail(orderEmail);
        applyOrderAddress(order, shippingAddr);
        if (resolvedPhone != null) {
            order.setShippingPhone(resolvedPhone);
        }
        order.setSubtotalAmount(pricing.subtotal());
        order.setShippingAmount(pricing.shipping());
        order.setTotalAmount(pricing.finalTotal());
        order.setStatus(OrderStatus.SUCCESS);
        order.setFulfillmentStatus("Placed");
        order.setRazorpayOrderId(null);
        order.setPaymentMethod("COD");
        order.setPaymentStatus("COD - Pay at Delivery");
        order.setCouponCode(pricing.appliedCouponCode());
        order.setDiscountAmount(pricing.discountAmount());
        order.setEstimatedDeliveryDate(LocalDate.now().plusDays(4));
        order.setSlipEmailStatus("PENDING");
        orderRepository.save(order);

        recordPaymentEntry(order, user, "COD", null, null, pricing.finalTotal(), "COD_PENDING", null);

        finalizePlacedOrder(user, order);
        sendSlipSafely(order);

        return buildOrderConfirmationPayload(order, "Cash on Delivery order placed successfully");
    }

    @Transactional
    public Map<String, Object> verifyPaymentAndReturnDetails(String username, VerifyPaymentRequest request) {
        User user = authService.getUserByUsername(username);

        Order order = orderRepository.findByRazorpayOrderId(request.getRazorpayOrderId())
                .orElseThrow(() -> new IllegalArgumentException("No order found for Razorpay order: " + request.getRazorpayOrderId()));

        if (!order.getUser().getUserId().equals(user.getUserId())) {
            throw new IllegalArgumentException("Unauthorized access to this order");
        }

        boolean isValid = verifySignature(
                request.getRazorpayOrderId(),
                request.getRazorpayPaymentId(),
                request.getRazorpaySignature(),
                keySecret
        );

        if (isValid) {
            order.setStatus(OrderStatus.SUCCESS);
            order.setFulfillmentStatus("Placed");
            order.setPaymentStatus("Paid");
            orderRepository.save(order);

            updatePaymentRecord(order, user, request.getRazorpayPaymentId(), "PAID", null);

            finalizePlacedOrder(user, order);
            sendSlipSafely(order);

            return buildOrderConfirmationPayload(order, "Payment verified and order placed successfully");
        } else {
            order.setStatus(OrderStatus.FAILED);
            order.setPaymentStatus("Failed");
            orderRepository.save(order);
            updatePaymentRecord(order, user, request.getRazorpayPaymentId(), "FAILED", "Invalid payment signature");
            return null;
        }
    }

    private void sendSlipSafely(Order order) {
        try {
            byte[] pdfBytes = paymentSlipPdfService.generateSlipPdf(order);
            emailService.sendPaymentSlipEmail(order, pdfBytes);
            order.setSlipEmailStatus("SENT");
            order.setSlipEmailError(null);
            orderRepository.save(order);
        } catch (Exception ex) {
            // Order remains confirmed even if payment slip email fails
            String sanitized = emailService.sanitizeError(ex);
            log.warn("Payment slip email failed for order {}: {}", order.getOrderId(), sanitized);
            order.setSlipEmailStatus("FAILED");
            order.setSlipEmailError(sanitized);
            orderRepository.save(order);
        }
    }

    private Map<String, Object> buildOrderConfirmationPayload(Order order, String message) {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("message", message);
        res.put("orderId", order.getOrderId());
        res.put("paymentMethod", order.getPaymentMethod());
        res.put("paymentStatus", order.getPaymentStatus());
        res.put("totalAmount", order.getTotalAmount());
        res.put("discountAmount", order.getDiscountAmount());
        res.put("customerEmail", order.getCustomerEmail());
        res.put("estimatedDeliveryDate", order.getEstimatedDeliveryDate());
        res.put("slipEmailStatus", order.getSlipEmailStatus());
        if (order.getSlipEmailError() != null) {
            res.put("slipEmailError", order.getSlipEmailError());
        }
        if (order.getCouponCode() != null) {
            res.put("couponCode", order.getCouponCode());
        }
        if (order.getShippingPhone() != null && !order.getShippingPhone().isBlank()) {
            res.put("shippingPhone", order.getShippingPhone());
        }
        if (order.getShippingPinCode() != null) {
            res.put("shippingName", order.getShippingName());
            res.put("shippingPhone", order.getShippingPhone());
            res.put("shippingPinCode", order.getShippingPinCode());
            res.put("shippingArea", order.getShippingArea());
            res.put("shippingDistrict", order.getShippingDistrict());
            res.put("shippingState", order.getShippingState());
            res.put("shippingCountry", order.getShippingCountry());
            res.put("shippingFullAddress", order.getShippingFullAddress());
        }
        return res;
    }

    private String resolveOrderEmail(String requestedEmail, User user) {
        String candidate = (requestedEmail != null && !requestedEmail.trim().isEmpty())
                ? requestedEmail.trim().toLowerCase()
                : (user.getEmail() != null ? user.getEmail().trim().toLowerCase() : "");
        if (!candidate.isEmpty() && !candidate.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new IllegalArgumentException("Please enter a valid email address");
        }
        return candidate;
    }

    private String resolveOrderPhone(User user,
                                   CheckoutRequest request,
                                   AddressService.ResolvedOrderAddress shippingAddr,
                                   boolean requireMobileNumber) {
        String explicitPhone = request != null ? request.getPhone() : null;
        if (explicitPhone != null && !explicitPhone.trim().isEmpty()) {
            String normalized = AddressService.normalizeAndRequirePhone(explicitPhone);
            if (request.getAddressId() != null) {
                addressService.backfillPhoneIfBlank(user.getUserId(), request.getAddressId(), normalized);
            }
            return normalized;
        }
        if (shippingAddr != null && shippingAddr.phone() != null && !shippingAddr.phone().trim().isEmpty()) {
            return AddressService.normalizeAndRequirePhone(shippingAddr.phone());
        }
        if (requireMobileNumber) {
            throw new IllegalArgumentException("Valid 10-digit mobile number is required to place an order");
        }
        return null;
    }

    private void applyOrderAddress(Order order, AddressService.ResolvedOrderAddress addr) {
        if (addr == null) return;
        order.setShippingName(addr.fullName());
        order.setShippingPhone(addr.phone());
        order.setShippingPinCode(addr.pinCode());
        order.setShippingArea(addr.area());
        order.setShippingDistrict(addr.district());
        order.setShippingState(addr.state());
        order.setShippingCountry(addr.country());
        order.setShippingFullAddress(addr.fullAddress());
    }

    private CheckoutPricing prepareCheckoutPricing(String username, String couponCode, User user) {
        CartResponse cart = cartService.getCart(username);
        if (cart.getItems() == null || cart.getItems().isEmpty()) {
            throw new IllegalArgumentException("Cart is empty. Cannot initiate checkout.");
        }

        BigDecimal discount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        String appliedCode = null;

        if (couponCode != null && !couponCode.trim().isEmpty()) {
            CouponService.CouponEvaluation eval = couponService.evaluateCoupon(couponCode, cart.getSubtotal(), user);
            discount = eval.discountAmount();
            appliedCode = eval.code();
        }

        BigDecimal finalTotal = cart.getTotal().subtract(discount);
        if (finalTotal.compareTo(BigDecimal.ONE) < 0) {
            finalTotal = BigDecimal.ONE;
        }
        finalTotal = finalTotal.setScale(2, RoundingMode.HALF_UP);

        return new CheckoutPricing(appliedCode, cart.getSubtotal(), cart.getShipping(), discount, finalTotal);
    }

    private void finalizePlacedOrder(User user, Order order) {
        List<CartItem> cartItems = cartItemRepository.findByUser_UserId(user.getUserId());
        if (cartItems.isEmpty()) {
            throw new IllegalArgumentException("Cart is empty");
        }

        List<OrderItem> savedItems = new ArrayList<>();
        for (CartItem ci : cartItems) {
            Product product = productRepository.findById(ci.getProduct().getProductId())
                    .orElseThrow(() -> new IllegalArgumentException("Product not found in catalog"));
            if (ci.getQuantity() == null || ci.getQuantity() <= 0) {
                throw new IllegalArgumentException("Invalid cart item quantity for " + product.getName());
            }

            // Verify live DB price and deduct stock (product_sizes + products) atomically inside @Transactional
            BigDecimal priceAtPurchase = product.getPrice();
            BigDecimal lineTotal = priceAtPurchase.multiply(BigDecimal.valueOf(ci.getQuantity()));
            productSizeService.deductStockForOrder(product, ci.getSize(), ci.getQuantity());

            OrderItem orderItem = new OrderItem(
                    order,
                    product,
                    ci.getQuantity(),
                    ci.getSize(),
                    priceAtPurchase,
                    lineTotal
            );
            savedItems.add(orderItemRepository.save(orderItem));
        }
        order.getOrderItems().clear();
        order.getOrderItems().addAll(savedItems);
        cartItemRepository.deleteByUser_UserId(user.getUserId());

        recordAdminOrderNotificationSafely(user, order, savedItems.size());
    }

    private void recordPaymentEntry(Order order,
                                    User user,
                                    String method,
                                    String razorpayOrderId,
                                    String razorpayPaymentId,
                                    BigDecimal amount,
                                    String status,
                                    String failureReason) {
        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setUser(user);
        payment.setPaymentMethod(method);
        payment.setRazorpayOrderId(razorpayOrderId);
        payment.setRazorpayPaymentId(razorpayPaymentId);
        payment.setAmount(amount);
        payment.setCurrency("INR");
        payment.setStatus(status);
        payment.setFailureReason(failureReason);
        paymentRepository.save(payment);
    }

    private void updatePaymentRecord(Order order, User user, String razorpayPaymentId, String status, String failureReason) {
        Payment payment = paymentRepository.findFirstByOrder_OrderIdOrderByIdDesc(order.getOrderId())
                .orElseGet(() -> {
                    Payment created = new Payment();
                    created.setOrder(order);
                    created.setUser(user);
                    created.setPaymentMethod(order.getPaymentMethod() != null ? order.getPaymentMethod() : "RAZORPAY");
                    created.setRazorpayOrderId(order.getRazorpayOrderId());
                    created.setAmount(order.getTotalAmount());
                    created.setCurrency("INR");
                    return created;
                });
        if (razorpayPaymentId != null && !razorpayPaymentId.isBlank()) {
            payment.setRazorpayPaymentId(razorpayPaymentId);
        }
        payment.setStatus(status);
        payment.setFailureReason(failureReason);
        paymentRepository.save(payment);
    }

    private void recordAdminOrderNotificationSafely(User user, Order order, int itemCount) {
        try {
            AdminNotification notif = new AdminNotification();
            notif.setOrderId(order.getOrderId());
            notif.setCustomerUsername(user.getUsername());
            notif.setCustomerEmail(order.getCustomerEmail() != null ? order.getCustomerEmail() : user.getEmail());
            notif.setCustomerPhone(order.getShippingPhone());
            notif.setTotalAmount(order.getTotalAmount());
            notif.setPaymentMethod(order.getPaymentMethod() != null ? order.getPaymentMethod() : "RAZORPAY");
            notif.setItemCount(itemCount);
            notif.setTitle("New Order #" + order.getOrderId());
            notif.setMessage(user.getUsername() + " ordered " + itemCount + " item(s) • Rs. "
                    + order.getTotalAmount() + " (" + notif.getPaymentMethod() + ")");
            notif.setReadByAdmin(false);
            adminNotificationRepository.save(notif);
        } catch (Exception ex) {
            log.warn("Failed to record admin notification for order {}: {}", order.getOrderId(), ex.getMessage());
        }

        try {
            String adminEmail = storeSettingsRepository.findById(1L)
                    .map(StoreSettings::getSupportEmail)
                    .filter(e -> e != null && !e.isBlank())
                    .orElse(null);
            if (adminEmail != null) {
                emailService.sendAdminOrderAlertEmail(adminEmail, order, itemCount);
            }
        } catch (Exception ex) {
            log.warn("Failed to send admin order alert email for order {}: {}", order.getOrderId(), emailService.sanitizeError(ex));
        }
    }

    private String generateOrderId() {
        String datePrefix = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        return "ORD" + datePrefix + String.format("%04d", (int) (Math.random() * 9000 + 1000));
    }

    private String createRazorpayRemoteOrder(long amountInPaise, String receiptOrderId) {
        try {
            JSONObject payload = new JSONObject();
            payload.put("amount", amountInPaise);
            payload.put("currency", "INR");
            payload.put("receipt", receiptOrderId);
            payload.put("payment_capture", 1);

            String credentials = Base64.getEncoder().encodeToString(
                    (keyId.trim() + ":" + keySecret.trim()).getBytes(StandardCharsets.UTF_8));

            HttpRequest httpRequest = HttpRequest.newBuilder()
                    .uri(URI.create(RAZORPAY_ORDERS_URL))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Basic " + credentials)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
                    .build();

            HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
            JSONObject respJson = new JSONObject(response.body());

            if (response.statusCode() >= 200 && response.statusCode() < 300 && respJson.has("id")) {
                return respJson.getString("id");
            }

            String desc = respJson.has("error")
                    ? respJson.getJSONObject("error").optString("description", "Razorpay rejected request")
                    : "HTTP " + response.statusCode();
            throw new IllegalArgumentException("Razorpay order creation failed: " + desc);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("Could not reach Razorpay API: " + e.getMessage());
        }
    }

    private boolean verifySignature(String orderId, String paymentId, String signature, String secret) {
        if (signature == null || signature.isBlank()) {
            return false;
        }
        if (!isRealRazorpayConfigured()
                && ("test_signature".equals(signature) || "mock_signature".equals(signature) || signature.startsWith("sim_"))) {
            return true;
        }
        try {
            String payload = orderId + "|" + paymentId;
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.trim().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] rawHmac = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : rawHmac) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return MessageDigest.isEqual(
                    hexString.toString().getBytes(StandardCharsets.UTF_8),
                    signature.toLowerCase().getBytes(StandardCharsets.UTF_8)
            );
        } catch (Exception e) {
            return false;
        }
    }

    private record CheckoutPricing(String appliedCouponCode, BigDecimal subtotal, BigDecimal shipping, BigDecimal discountAmount, BigDecimal finalTotal) {}
}
