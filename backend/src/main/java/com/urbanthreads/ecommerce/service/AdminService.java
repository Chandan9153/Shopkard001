package com.urbanthreads.ecommerce.service;

import com.urbanthreads.ecommerce.dto.AddProductRequest;
import com.urbanthreads.ecommerce.dto.BusinessReportResponse;
import com.urbanthreads.ecommerce.dto.ModifyUserRequest;
import com.urbanthreads.ecommerce.dto.UserResponse;
import com.urbanthreads.ecommerce.entity.*;
import com.urbanthreads.ecommerce.repository.*;
import org.json.JSONObject;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class AdminService {

    private static final List<String> ALLOWED_FULFILLMENT_STATUSES = List.of(
            "Placed", "Packed", "Shipped", "Delivered", "Cancelled"
    );
    private static final List<String> ALLOWED_RETURN_STATUSES = List.of(
            "NONE", "REQUESTED", "APPROVED", "REFUNDED", "REJECTED"
    );

    private final ProductRepository productRepository;
    private final ProductImageRepository productImageRepository;
    private final ProductSizeRepository productSizeRepository;
    private final ProductSizeService productSizeService;
    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final CartItemRepository cartItemRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final ProductReviewRepository productReviewRepository;
    private final WishlistItemRepository wishlistItemRepository;
    private final SavedAddressRepository savedAddressRepository;
    private final CouponRepository couponRepository;
    private final StoreSettingsRepository storeSettingsRepository;
    private final AdminReportLogRepository adminReportLogRepository;
    private final AdminAuditLogRepository adminAuditLogRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final CustomerQueryRepository customerQueryRepository;
    private final AdminNotificationRepository adminNotificationRepository;
    private final PaymentSlipPdfService paymentSlipPdfService;
    private final JwtTokenRepository jwtTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;

    public AdminService(ProductRepository productRepository,
                        ProductImageRepository productImageRepository,
                        ProductSizeRepository productSizeRepository,
                        ProductSizeService productSizeService,
                        CategoryRepository categoryRepository,
                        UserRepository userRepository,
                        CartItemRepository cartItemRepository,
                        OrderRepository orderRepository,
                        OrderItemRepository orderItemRepository,
                        ProductReviewRepository productReviewRepository,
                        WishlistItemRepository wishlistItemRepository,
                        SavedAddressRepository savedAddressRepository,
                        CouponRepository couponRepository,
                        StoreSettingsRepository storeSettingsRepository,
                        AdminReportLogRepository adminReportLogRepository,
                        AdminAuditLogRepository adminAuditLogRepository,
                        ChatMessageRepository chatMessageRepository,
                        CustomerQueryRepository customerQueryRepository,
                        AdminNotificationRepository adminNotificationRepository,
                        PaymentSlipPdfService paymentSlipPdfService,
                        JwtTokenRepository jwtTokenRepository,
                        PasswordEncoder passwordEncoder,
                        EmailService emailService) {
        this.productRepository = productRepository;
        this.productImageRepository = productImageRepository;
        this.productSizeRepository = productSizeRepository;
        this.productSizeService = productSizeService;
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
        this.cartItemRepository = cartItemRepository;
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.productReviewRepository = productReviewRepository;
        this.wishlistItemRepository = wishlistItemRepository;
        this.savedAddressRepository = savedAddressRepository;
        this.couponRepository = couponRepository;
        this.storeSettingsRepository = storeSettingsRepository;
        this.adminReportLogRepository = adminReportLogRepository;
        this.adminAuditLogRepository = adminAuditLogRepository;
        this.chatMessageRepository = chatMessageRepository;
        this.customerQueryRepository = customerQueryRepository;
        this.adminNotificationRepository = adminNotificationRepository;
        this.paymentSlipPdfService = paymentSlipPdfService;
        this.jwtTokenRepository = jwtTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
    }

    // =========================================================================
    // PRODUCTS & INVENTORY
    // =========================================================================

    @Transactional
    public Product addProduct(AddProductRequest request, String adminUsername) {
        Category category = categoryRepository.findByCategoryName(request.getCategory().trim())
                .orElseGet(() -> categoryRepository.save(new Category(request.getCategory().trim())));

        Product product = new Product();
        product.setName(request.getName().trim());
        product.setDescription(request.getDescription());
        product.setPrice(request.getPrice());
        product.setStock(request.getStock());
        product.setCategory(category);

        Product savedProduct = productRepository.save(product);
        productSizeService.updateSizeStock(savedProduct, request.getStock(), null);

        if (request.getImageUrl() != null && !request.getImageUrl().trim().isEmpty()) {
            ProductImage image = new ProductImage(savedProduct, request.getImageUrl().trim());
            productImageRepository.save(image);
            savedProduct.getImages().add(image);
        }

        recordAudit(adminUsername, "PRODUCT_ADD", "Product", String.valueOf(savedProduct.getProductId()),
                "Added product '" + savedProduct.getName() + "' (Stock: " + savedProduct.getStock() + ", Price: Rs. " + savedProduct.getPrice() + ")");

        return savedProduct;
    }

    public Product addProduct(AddProductRequest request) {
        return addProduct(request, "admin");
    }

    @Transactional
    @SuppressWarnings("unchecked")
    public Map<String, Object> updateProduct(Long productId, Map<String, Object> payload, String adminUsername) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found: " + productId));

        if (payload.get("name") != null && !payload.get("name").toString().isBlank()) {
            product.setName(payload.get("name").toString().trim());
        }
        if (payload.containsKey("description")) {
            product.setDescription(payload.get("description") != null ? payload.get("description").toString() : "");
        }
        if (payload.get("price") != null && !payload.get("price").toString().isBlank()) {
            BigDecimal newPrice = new BigDecimal(payload.get("price").toString()).setScale(2, RoundingMode.HALF_UP);
            if (newPrice.compareTo(BigDecimal.ONE) < 0) {
                throw new IllegalArgumentException("Price must be at least Rs. 1");
            }
            product.setPrice(newPrice);
        }
        if (payload.get("category") != null && !payload.get("category").toString().isBlank()) {
            String catName = payload.get("category").toString().trim();
            Category category = categoryRepository.findByCategoryName(catName)
                    .orElseGet(() -> categoryRepository.save(new Category(catName)));
            product.setCategory(category);
        }
        if (payload.get("imageUrl") != null && !payload.get("imageUrl").toString().isBlank()) {
            String newUrl = payload.get("imageUrl").toString().trim();
            product.getImages().clear();
            ProductImage img = new ProductImage(product, newUrl);
            product.getImages().add(img);
        }

        productRepository.save(product);

        if (payload.get("sizeStock") instanceof Map<?, ?> rawMap && !rawMap.isEmpty()) {
            Map<String, Integer> sizeMap = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : rawMap.entrySet()) {
                sizeMap.put(String.valueOf(entry.getKey()), Integer.valueOf(String.valueOf(entry.getValue())));
            }
            productSizeService.updateSizeStock(product, null, sizeMap);
        } else if (payload.get("stock") != null && !payload.get("stock").toString().isBlank()) {
            Integer newStock = Integer.valueOf(payload.get("stock").toString());
            productSizeService.updateSizeStock(product, newStock, null);
        }

        recordAudit(adminUsername, "PRODUCT_EDIT", "Product", String.valueOf(productId),
                "Edited product '" + product.getName() + "' (Price: Rs. " + product.getPrice() + ", Stock: " + product.getStock() + ")");

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("message", "Product updated successfully");
        res.put("productId", product.getProductId());
        res.put("name", product.getName());
        res.put("description", product.getDescription());
        res.put("price", product.getPrice());
        res.put("stock", product.getStock());
        res.put("categoryName", product.getCategory() != null ? product.getCategory().getCategoryName() : "General");
        res.put("sizeStock", productSizeService.getSizeStockMap(product));
        return res;
    }

    @Transactional
    public void deleteProduct(Long productId, String adminUsername) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found with ID: " + productId));

        String name = product.getName();
        cartItemRepository.deleteByProduct_ProductId(productId);
        productReviewRepository.deleteByProduct_ProductId(productId);
        wishlistItemRepository.deleteByProduct_ProductId(productId);
        productSizeRepository.deleteByProduct_ProductId(productId);
        productRepository.delete(product);

        recordAudit(adminUsername, "PRODUCT_DELETE", "Product", String.valueOf(productId),
                "Deleted product '" + name + "'");
    }

    @Transactional
    public void deleteProduct(Long productId) {
        deleteProduct(productId, "admin");
    }

    @Transactional(readOnly = true)
    public Map<String, Integer> getProductSizeStock(Long productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found: " + productId));
        return productSizeService.getSizeStockMap(product);
    }

    @Transactional
    public Map<String, Object> updateStock(Long productId, Integer newStock, Map<String, Integer> sizeStockMap, String adminUsername) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found: " + productId));

        int prevStock = product.getStock() != null ? product.getStock() : 0;
        Map<String, Integer> updatedSizes = productSizeService.updateSizeStock(product, newStock, sizeStockMap);
        int computedTotal = product.getStock() != null ? product.getStock() : 0;

        recordAudit(adminUsername, "STOCK_CHANGE", "Product", String.valueOf(productId),
                "Stock updated for '" + product.getName() + "': " + prevStock + " -> " + computedTotal);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("message", "Stock updated successfully");
        res.put("productId", productId);
        res.put("stock", computedTotal);
        res.put("sizeStock", updatedSizes);
        return res;
    }

    @Transactional
    public void updateStock(Long productId, Integer newStock) {
        updateStock(productId, newStock, null, "admin");
    }

    @Transactional
    public Map<String, Object> updateProductPrice(Long productId, BigDecimal newPrice, String adminUsername) {
        if (newPrice == null || newPrice.compareTo(BigDecimal.ONE) < 0) {
            throw new IllegalArgumentException("Price must be at least Rs. 1");
        }
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found: " + productId));
        BigDecimal oldPrice = product.getPrice();
        BigDecimal normalized = newPrice.setScale(2, RoundingMode.HALF_UP);
        product.setPrice(normalized);
        productRepository.save(product);

        recordAudit(adminUsername, "PRICE_CHANGE", "Product", String.valueOf(productId),
                "Price changed for '" + product.getName() + "': Rs. " + oldPrice + " -> Rs. " + normalized);

        return Map.of("message", "Price updated successfully", "productId", productId, "price", normalized);
    }

    // =========================================================================
    // USERS / CUSTOMERS
    // =========================================================================

    @Transactional(readOnly = true)
    public UserResponse getUserById(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found with ID: " + userId));

        return new UserResponse(
                user.getUserId(),
                user.getUsername(),
                user.getEmail(),
                user.getRole().name(),
                user.getCreatedAt()
        );
    }

    @Transactional
    public UserResponse modifyUser(ModifyUserRequest request) {
        User user = userRepository.findById(request.getUserId())
                .orElseThrow(() -> new IllegalArgumentException("User not found with ID: " + request.getUserId()));

        if (request.getUsername() != null && !request.getUsername().trim().isEmpty()) {
            String newUsername = request.getUsername().trim();
            if (!newUsername.equalsIgnoreCase(user.getUsername()) && userRepository.existsByUsername(newUsername)) {
                throw new IllegalArgumentException("Username '" + newUsername + "' is already taken");
            }
            user.setUsername(newUsername);
        }

        if (request.getEmail() != null && !request.getEmail().trim().isEmpty()) {
            String newEmail = request.getEmail().trim().toLowerCase();
            if (!newEmail.equalsIgnoreCase(user.getEmail()) && userRepository.existsByEmail(newEmail)) {
                throw new IllegalArgumentException("Email '" + newEmail + "' is already registered");
            }
            user.setEmail(newEmail);
        }

        if (request.getRole() != null && !request.getRole().trim().isEmpty()) {
            try {
                Role role = Role.valueOf(request.getRole().trim().toUpperCase());
                user.setRole(role);
            } catch (Exception e) {
                throw new IllegalArgumentException("Role must be either ADMIN or CUSTOMER");
            }
        }

        User updatedUser = userRepository.save(user);
        return new UserResponse(
                updatedUser.getUserId(),
                updatedUser.getUsername(),
                updatedUser.getEmail(),
                updatedUser.getRole().name(),
                updatedUser.getCreatedAt()
        );
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getCustomersList() {
        List<User> customers = userRepository.findAll().stream()
                .filter(u -> u.getRole() == Role.CUSTOMER)
                .sorted(Comparator.comparing(User::getUserId))
                .collect(Collectors.toList());

        List<Order> allOrders = orderRepository.findAll();
        Map<Long, List<Order>> ordersByUser = allOrders.stream()
                .filter(o -> o.getUser() != null && o.getStatus() == OrderStatus.SUCCESS)
                .collect(Collectors.groupingBy(o -> o.getUser().getUserId()));

        List<Map<String, Object>> list = new ArrayList<>();
        for (User u : customers) {
            List<Order> userOrders = ordersByUser.getOrDefault(u.getUserId(), List.of());
            BigDecimal totalSpent = userOrders.stream()
                    .filter(o -> !"Cancelled".equalsIgnoreCase(o.getFulfillmentStatus()))
                    .map(Order::getTotalAmount)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            long totalItemsBought = userOrders.stream()
                    .filter(o -> !"Cancelled".equalsIgnoreCase(o.getFulfillmentStatus()))
                    .flatMap(o -> o.getOrderItems() != null ? o.getOrderItems().stream() : java.util.stream.Stream.empty())
                    .mapToLong(oi -> oi.getQuantity() != null ? oi.getQuantity() : 0L)
                    .sum();

            LocalDateTime lastOrderDate = userOrders.stream()
                    .map(Order::getCreatedAt)
                    .filter(Objects::nonNull)
                    .max(LocalDateTime::compareTo)
                    .orElse(null);

            List<SavedAddress> addrs = savedAddressRepository.findByUser_UserIdOrderByIsDefaultDescUpdatedAtDesc(u.getUserId());
            String primaryAddress = addrs.isEmpty() ? "-" : formatAddressSummary(addrs.get(0));
            String primaryPhone = addrs.stream()
                    .map(SavedAddress::getPhone)
                    .filter(p -> p != null && !p.isBlank())
                    .findFirst()
                    .orElseGet(() -> userOrders.stream()
                            .map(Order::getShippingPhone)
                            .filter(p -> p != null && !p.isBlank())
                            .findFirst()
                            .orElse("-"));

            int cartCount = cartItemRepository.findByUser_UserId(u.getUserId()).stream()
                    .mapToInt(ci -> ci.getQuantity() != null ? ci.getQuantity() : 0)
                    .sum();
            int wishlistCount = wishlistItemRepository.findByUser_UserIdOrderByCreatedAtDesc(u.getUserId()).size();
            int queryCount = customerQueryRepository.findByUser_UserIdOrderByCreatedAtDesc(u.getUserId()).size();

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("userId", u.getUserId());
            m.put("username", u.getUsername());
            m.put("email", u.getEmail());
            m.put("phone", primaryPhone);
            m.put("passwordProtected", u.getPassword() != null && !u.getPassword().isBlank());
            m.put("queryCount", queryCount);
            m.put("orderCount", userOrders.size());
            m.put("totalItemsBought", totalItemsBought);
            m.put("totalSpent", totalSpent.setScale(2, RoundingMode.HALF_UP));
            m.put("primaryAddress", primaryAddress);
            m.put("addressCount", addrs.size());
            m.put("cartItemCount", cartCount);
            m.put("wishlistCount", wishlistCount);
            m.put("lastOrderDate", lastOrderDate);
            m.put("createdAt", u.getCreatedAt());
            list.add(m);
        }
        return list;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getCustomerDetail(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Customer not found: " + userId));

        List<SavedAddress> savedAddresses = savedAddressRepository
                .findByUser_UserIdOrderByIsDefaultDescUpdatedAtDesc(userId);
        List<Map<String, Object>> addrList = savedAddresses.stream().map(a -> {
            Map<String, Object> am = new LinkedHashMap<>();
            am.put("id", a.getId());
            am.put("label", a.getLabel());
            am.put("fullName", a.getFullName());
            am.put("phone", a.getPhone());
            am.put("pinCode", a.getPinCode());
            am.put("area", a.getArea());
            am.put("district", a.getDistrict());
            am.put("state", a.getState());
            am.put("country", a.getCountry());
            am.put("fullAddress", a.getFullAddress());
            am.put("isDefault", a.isDefault());
            return am;
        }).collect(Collectors.toList());

        List<Order> orders = orderRepository.findByUser_UserIdOrderByCreatedAtDesc(userId);
        List<Map<String, Object>> orderDetails = orders.stream().map(this::mapOrderDetail).collect(Collectors.toList());

        List<Order> activeConfirmed = orders.stream()
                .filter(o -> o.getStatus() == OrderStatus.SUCCESS && !"Cancelled".equalsIgnoreCase(o.getFulfillmentStatus()))
                .collect(Collectors.toList());

        BigDecimal totalSpent = activeConfirmed.stream()
                .map(Order::getTotalAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal avgOrderValue = activeConfirmed.isEmpty()
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : totalSpent.divide(BigDecimal.valueOf(activeConfirmed.size()), 2, RoundingMode.HALF_UP);

        long totalItemsPurchased = activeConfirmed.stream()
                .flatMap(o -> o.getOrderItems() != null ? o.getOrderItems().stream() : java.util.stream.Stream.empty())
                .mapToLong(oi -> oi.getQuantity() != null ? oi.getQuantity() : 0L)
                .sum();

        LocalDateTime lastOrderDate = orders.stream()
                .map(Order::getCreatedAt)
                .filter(Objects::nonNull)
                .max(LocalDateTime::compareTo)
                .orElse(null);

        String phone = savedAddresses.stream()
                .map(SavedAddress::getPhone)
                .filter(p -> p != null && !p.isBlank())
                .findFirst()
                .orElseGet(() -> orders.stream()
                        .map(Order::getShippingPhone)
                        .filter(p -> p != null && !p.isBlank())
                        .findFirst()
                        .orElse("-"));

        // Active Shopping Cart items
        List<CartItem> cartEntities = cartItemRepository.findByUser_UserId(userId);
        BigDecimal cartSubtotal = BigDecimal.ZERO;
        List<Map<String, Object>> cartItems = new ArrayList<>();
        for (CartItem ci : cartEntities) {
            Product prod = ci.getProduct();
            BigDecimal unit = prod != null && prod.getPrice() != null ? prod.getPrice() : BigDecimal.ZERO;
            BigDecimal lineTotal = unit.multiply(BigDecimal.valueOf(ci.getQuantity() != null ? ci.getQuantity() : 1));
            cartSubtotal = cartSubtotal.add(lineTotal);
            Map<String, Object> cm = new LinkedHashMap<>();
            cm.put("productId", prod != null ? prod.getProductId() : null);
            cm.put("productName", prod != null ? prod.getName() : "Product");
            cm.put("categoryName", prod != null && prod.getCategory() != null ? prod.getCategory().getCategoryName() : "");
            cm.put("size", ci.getSize() != null ? ci.getSize() : "M");
            cm.put("quantity", ci.getQuantity());
            cm.put("unitPrice", unit.setScale(2, RoundingMode.HALF_UP));
            cm.put("lineTotal", lineTotal.setScale(2, RoundingMode.HALF_UP));
            cartItems.add(cm);
        }

        // Saved Wishlist items
        List<Map<String, Object>> wishlistItems = wishlistItemRepository.findByUser_UserIdOrderByCreatedAtDesc(userId).stream()
                .map(wi -> {
                    Product prod = wi.getProduct();
                    Map<String, Object> wm = new LinkedHashMap<>();
                    wm.put("productId", prod != null ? prod.getProductId() : null);
                    wm.put("productName", prod != null ? prod.getName() : "Product");
                    wm.put("categoryName", prod != null && prod.getCategory() != null ? prod.getCategory().getCategoryName() : "");
                    wm.put("price", prod != null ? prod.getPrice() : BigDecimal.ZERO);
                    wm.put("addedAt", wi.getCreatedAt());
                    return wm;
                }).collect(Collectors.toList());

        // Customer's Product Reviews
        List<Map<String, Object>> reviews = productReviewRepository.findByUser_UserIdOrderByCreatedAtDesc(userId).stream()
                .map(r -> {
                    Map<String, Object> rm = new LinkedHashMap<>();
                    rm.put("id", r.getId());
                    rm.put("productName", r.getProduct() != null ? r.getProduct().getName() : "Product");
                    rm.put("rating", r.getRating());
                    rm.put("title", r.getTitle());
                    rm.put("comment", r.getComment());
                    rm.put("verifiedPurchase", r.isVerifiedPurchase());
                    rm.put("hiddenByAdmin", r.isHiddenByAdmin());
                    rm.put("createdAt", r.getCreatedAt());
                    return rm;
                }).collect(Collectors.toList());

        // Customer's Chatbot Conversations
        List<Map<String, Object>> chatMessages = chatMessageRepository.findBySession_User_UserIdOrderByCreatedAtDesc(userId).stream()
                .limit(30)
                .map(m -> {
                    Map<String, Object> ch = new LinkedHashMap<>();
                    ch.put("id", m.getId());
                    ch.put("userMessage", m.getUserMessage());
                    ch.put("botReply", m.getBotReply());
                    ch.put("detectedIntent", m.getDetectedIntent());
                    ch.put("unanswered", m.isUnanswered());
                    ch.put("createdAt", m.getCreatedAt());
                    return ch;
                }).collect(Collectors.toList());

        // Customer's Support Queries & Complaints
        List<Map<String, Object>> supportQueries = customerQueryRepository.findByUser_UserIdOrderByCreatedAtDesc(userId).stream()
                .map(q -> {
                    Map<String, Object> qm = new LinkedHashMap<>();
                    qm.put("id", q.getId());
                    qm.put("category", q.getCategory());
                    qm.put("subject", q.getSubject());
                    qm.put("question", q.getQuestion());
                    qm.put("orderId", q.getOrderId());
                    qm.put("status", q.getStatus());
                    qm.put("adminReply", q.getAdminReply());
                    qm.put("createdAt", q.getCreatedAt());
                    return qm;
                }).collect(Collectors.toList());

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("userId", user.getUserId());
        res.put("username", user.getUsername());
        res.put("email", user.getEmail());
        res.put("phone", phone);
        res.put("role", user.getRole().name());
        res.put("passwordProtected", user.getPassword() != null && !user.getPassword().isBlank());
        res.put("mustChangePassword", Boolean.TRUE.equals(user.getMustChangePassword()));
        res.put("createdAt", user.getCreatedAt());
        res.put("totalOrders", orders.size());
        res.put("activeOrderCount", activeConfirmed.size());
        res.put("totalItemsPurchased", totalItemsPurchased);
        res.put("totalSpent", totalSpent.setScale(2, RoundingMode.HALF_UP));
        res.put("averageOrderValue", avgOrderValue);
        res.put("lastOrderDate", lastOrderDate);
        res.put("cartSubtotal", cartSubtotal.setScale(2, RoundingMode.HALF_UP));
        res.put("addresses", addrList);
        res.put("orders", orderDetails);
        res.put("cartItems", cartItems);
        res.put("wishlistItems", wishlistItems);
        res.put("reviews", reviews);
        res.put("chatMessages", chatMessages);
        res.put("supportQueries", supportQueries);
        return res;
    }

    @Transactional
    public Map<String, Object> resetCustomerPassword(Long userId, String newPassword, String adminUsername) {
        return resetCustomerPassword(userId, newPassword, false, false, adminUsername);
    }

    @Transactional
    public Map<String, Object> resetCustomerPassword(Long userId, String newPassword,
                                                     boolean autoGenerate, boolean sendEmail, String adminUsername) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Customer not found: " + userId));
        if (user.getRole() != Role.CUSTOMER) {
            throw new IllegalArgumentException("Password reset here is restricted to customer accounts");
        }

        String effectivePassword;
        if (autoGenerate || newPassword == null || newPassword.isBlank()) {
            effectivePassword = generateReadableTempPassword();
        } else {
            effectivePassword = newPassword.trim();
            if (effectivePassword.length() < 6) {
                throw new IllegalArgumentException("New password must have at least 6 characters");
            }
        }

        user.setPassword(passwordEncoder.encode(effectivePassword));
        user.setMustChangePassword(true);
        userRepository.save(user);
        jwtTokenRepository.deleteByUser(user);

        boolean emailSent = false;
        String emailNote = "";
        if (sendEmail) {
            try {
                emailService.sendTempPasswordEmail(user.getEmail(), user.getUsername(), effectivePassword);
                emailSent = true;
                emailNote = "Sent to " + user.getEmail();
            } catch (Exception ex) {
                emailNote = "Saved! Email not sent (" + emailService.sanitizeError(ex) + ") — copy the temporary password below to send manually.";
            }
        }

        recordAudit(adminUsername, "CUSTOMER_PASSWORD_RESET", "User", String.valueOf(userId),
                "Issued temporary password for customer '" + user.getUsername() + "'"
                        + (emailSent ? " (emailed)" : ""));

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("userId", user.getUserId());
        res.put("username", user.getUsername());
        res.put("email", user.getEmail());
        res.put("temporaryPassword", effectivePassword);
        res.put("mustChangePassword", true);
        res.put("emailSent", emailSent);
        res.put("emailNote", emailNote);
        res.put("message", "Temporary password set for " + user.getUsername() + ". Share it so they can sign in and change it.");
        return res;
    }

    private String generateReadableTempPassword() {
        String chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789";
        java.security.SecureRandom rng = new java.security.SecureRandom();
        StringBuilder sb = new StringBuilder("Sk#");
        for (int i = 0; i < 6; i++) {
            sb.append(chars.charAt(rng.nextInt(chars.length())));
        }
        return sb.toString();
    }

    // =========================================================================
    // DASHBOARD OVERVIEW (100% REAL DATABASE METRICS)
    // =========================================================================

    @Transactional(readOnly = true)
    public Map<String, Object> getDashboardOverview() {
        List<Product> allProducts = productRepository.findAll();
        List<Order> allOrders = orderRepository.findAll();
        long totalCustomers = userRepository.findAll().stream().filter(u -> u.getRole() == Role.CUSTOMER).count();

        long totalSkus = allProducts.size();
        long totalStock = allProducts.stream().mapToLong(p -> p.getStock() != null ? p.getStock() : 0).sum();
        long lowStockCount = allProducts.stream().filter(p -> p.getStock() != null && p.getStock() > 0 && p.getStock() <= 30).count();
        long outOfStockCount = allProducts.stream().filter(p -> p.getStock() == null || p.getStock() <= 0).count();

        // Confirmed orders & non-cancelled revenue orders
        List<Order> confirmedOrders = allOrders.stream()
                .filter(o -> o.getStatus() == OrderStatus.SUCCESS)
                .collect(Collectors.toList());

        List<Order> activeRevenueOrders = confirmedOrders.stream()
                .filter(o -> !"Cancelled".equalsIgnoreCase(o.getFulfillmentStatus()))
                .collect(Collectors.toList());

        BigDecimal totalSales = activeRevenueOrders.stream()
                .map(Order::getTotalAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        long totalOrders = confirmedOrders.size();
        long activeOrderCount = activeRevenueOrders.size();
        BigDecimal averageOrderValue = activeOrderCount > 0
                ? totalSales.divide(BigDecimal.valueOf(activeOrderCount), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        // Real Category Stock Distribution (sum matches exact totalStock)
        List<Category> dbCategories = categoryRepository.findAll();
        Map<String, Long> categoryDistribution = new LinkedHashMap<>();
        for (Category c : dbCategories) {
            categoryDistribution.put(c.getCategoryName(), 0L);
        }
        for (Product p : allProducts) {
            String cat = p.getCategory() != null ? p.getCategory().getCategoryName() : "General";
            categoryDistribution.put(cat, categoryDistribution.getOrDefault(cat, 0L) + (p.getStock() != null ? p.getStock() : 0L));
        }

        // Real Product Sales Aggregation from order_items (Today, This Month, This Year & All-Time)
        Map<Long, Long> unitsSoldToday = new HashMap<>();
        Map<Long, BigDecimal> revenueToday = new HashMap<>();
        Map<Long, Long> unitsSoldThisMonth = new HashMap<>();
        Map<Long, BigDecimal> revenueThisMonth = new HashMap<>();
        Map<Long, Long> unitsSoldThisYear = new HashMap<>();
        Map<Long, BigDecimal> revenueThisYear = new HashMap<>();
        Map<Long, Long> unitsSoldAllTime = new HashMap<>();
        Map<Long, BigDecimal> revenueAllTime = new HashMap<>();

        LocalDate todayDate = LocalDate.now();
        YearMonth currentMonth = YearMonth.now();
        int currentYear = todayDate.getYear();

        for (Order o : activeRevenueOrders) {
            boolean isToday = o.getCreatedAt() != null && o.getCreatedAt().toLocalDate().equals(todayDate);
            boolean inCurrentMonth = o.getCreatedAt() != null && YearMonth.from(o.getCreatedAt()).equals(currentMonth);
            boolean inCurrentYear = o.getCreatedAt() != null && o.getCreatedAt().getYear() == currentYear;
            if (o.getOrderItems() == null) continue;
            for (OrderItem oi : o.getOrderItems()) {
                if (oi.getProduct() == null) continue;
                Long pid = oi.getProduct().getProductId();
                long qty = oi.getQuantity() != null ? oi.getQuantity() : 0L;
                BigDecimal lineRev = oi.getTotalPrice() != null ? oi.getTotalPrice() : BigDecimal.ZERO;

                unitsSoldAllTime.merge(pid, qty, Long::sum);
                revenueAllTime.merge(pid, lineRev, BigDecimal::add);

                if (isToday) {
                    unitsSoldToday.merge(pid, qty, Long::sum);
                    revenueToday.merge(pid, lineRev, BigDecimal::add);
                }
                if (inCurrentMonth) {
                    unitsSoldThisMonth.merge(pid, qty, Long::sum);
                    revenueThisMonth.merge(pid, lineRev, BigDecimal::add);
                }
                if (inCurrentYear) {
                    unitsSoldThisYear.merge(pid, qty, Long::sum);
                    revenueThisYear.merge(pid, lineRev, BigDecimal::add);
                }
            }
        }

        // Ranked products Max -> Min for All-Time + Day / Month / Year
        List<Map<String, Object>> rankedProducts = rankProductsByWindow(allProducts, unitsSoldAllTime, revenueAllTime);
        Map<String, List<Map<String, Object>>> rankedProductsByPeriod = new LinkedHashMap<>();
        rankedProductsByPeriod.put("day", rankProductsByWindow(allProducts, unitsSoldToday, revenueToday));
        rankedProductsByPeriod.put("month", rankProductsByWindow(allProducts, unitsSoldThisMonth, revenueThisMonth));
        rankedProductsByPeriod.put("year", rankProductsByWindow(allProducts, unitsSoldThisYear, revenueThisYear));
        rankedProductsByPeriod.put("all", rankedProducts);

        List<Map<String, Object>> topSelling = rankedProducts.stream().limit(6).collect(Collectors.toList());

        // Best-selling product THIS MONTH
        Map<String, Object> bestSellingThisMonth = null;
        if (!unitsSoldThisMonth.isEmpty()) {
            bestSellingThisMonth = allProducts.stream()
                    .filter(p -> unitsSoldThisMonth.getOrDefault(p.getProductId(), 0L) > 0)
                    .max(Comparator.comparingLong((Product p) -> unitsSoldThisMonth.getOrDefault(p.getProductId(), 0L))
                            .thenComparing(p -> revenueThisMonth.getOrDefault(p.getProductId(), BigDecimal.ZERO)))
                    .map(p -> {
                        Map<String, Object> bm = new LinkedHashMap<>();
                        bm.put("id", p.getProductId());
                        bm.put("name", p.getName());
                        bm.put("category", p.getCategory() != null ? p.getCategory().getCategoryName() : "General");
                        bm.put("price", p.getPrice());
                        bm.put("unitsSold", unitsSoldThisMonth.getOrDefault(p.getProductId(), 0L));
                        bm.put("revenue", revenueThisMonth.getOrDefault(p.getProductId(), BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP));
                        bm.put("stock", p.getStock());
                        return bm;
                    })
                    .orElse(null);
        }

        // Low stock / out of stock items (up to 10)
        List<Map<String, Object>> lowStock = allProducts.stream()
                .filter(p -> p.getStock() == null || p.getStock() <= 30)
                .sorted(Comparator.comparingInt(p -> p.getStock() != null ? p.getStock() : 0))
                .limit(10)
                .map(p -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("productId", "P" + (1000 + p.getProductId()));
                    m.put("id", p.getProductId());
                    m.put("name", p.getName());
                    m.put("stock", p.getStock() != null ? p.getStock() : 0);
                    m.put("type", p.getCategory() != null ? p.getCategory().getCategoryName() : "General");
                    m.put("price", p.getPrice());
                    m.put("sizeStock", parseOrInitSizeStock(p));
                    return m;
                })
                .collect(Collectors.toList());

        // Recent confirmed customer orders (newest 8)
        List<Map<String, Object>> recentOrders = allOrders.stream()
                .filter(o -> o.getStatus() == OrderStatus.SUCCESS && o.getCreatedAt() != null)
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .limit(8)
                .map(o -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("orderId", o.getOrderId());
                    m.put("date", o.getCreatedAt());
                    m.put("total", o.getTotalAmount());
                    m.put("status", o.getStatus().name());
                    m.put("fulfillmentStatus", resolveFulfillmentStatus(o));
                    m.put("returnStatus", o.getReturnStatus() != null ? o.getReturnStatus() : "NONE");
                    m.put("paymentMethod", o.getPaymentMethod() != null ? o.getPaymentMethod() : "RAZORPAY");
                    m.put("paymentStatus", o.getPaymentStatus() != null ? o.getPaymentStatus() : o.getStatus().name());
                    m.put("userId", o.getUser() != null ? o.getUser().getUserId() : null);
                    m.put("customer", o.getUser() != null ? o.getUser().getUsername() : "customer");
                    m.put("customerEmail", o.getCustomerEmail() != null ? o.getCustomerEmail()
                            : (o.getUser() != null ? o.getUser().getEmail() : ""));
                    m.put("shippingName", o.getShippingName());
                    m.put("shippingPhone", o.getShippingPhone());
                    m.put("itemCount", o.getOrderItems() != null ? o.getOrderItems().size() : 0);
                    return m;
                })
                .collect(Collectors.toList());

        // Real Sales Chart series: Today vs Yesterday, This Week (7d), This Month (30d/6m)
        Map<String, Object> salesChart = buildSalesChartData(activeRevenueOrders);

        Map<String, Object> kpisByPeriod = new LinkedHashMap<>();
        kpisByPeriod.put("day", buildPeriodKpi(activeRevenueOrders.stream()
                .filter(o -> o.getCreatedAt() != null && o.getCreatedAt().toLocalDate().equals(todayDate))
                .collect(Collectors.toList())));
        kpisByPeriod.put("month", buildPeriodKpi(activeRevenueOrders.stream()
                .filter(o -> o.getCreatedAt() != null && YearMonth.from(o.getCreatedAt()).equals(currentMonth))
                .collect(Collectors.toList())));
        kpisByPeriod.put("year", buildPeriodKpi(activeRevenueOrders.stream()
                .filter(o -> o.getCreatedAt() != null && o.getCreatedAt().getYear() == currentYear)
                .collect(Collectors.toList())));
        kpisByPeriod.put("all", buildPeriodKpi(activeRevenueOrders));

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("totalSkus", totalSkus);
        res.put("totalStock", totalStock);
        res.put("lowStockCount", lowStockCount);
        res.put("outOfStockCount", outOfStockCount);
        res.put("totalSales", totalSales);
        res.put("totalOrders", totalOrders);
        res.put("activeOrderCount", activeOrderCount);
        res.put("totalCustomers", totalCustomers);
        res.put("averageOrderValue", averageOrderValue);
        res.put("kpisByPeriod", kpisByPeriod);
        res.put("categoryDistribution", categoryDistribution);
        res.put("bestSellingThisMonth", bestSellingThisMonth);
        res.put("topSelling", topSelling);
        res.put("rankedProducts", rankedProducts);
        res.put("rankedProductsByPeriod", rankedProductsByPeriod);
        res.put("lowStock", lowStock);
        res.put("recentOrders", recentOrders);
        res.put("salesChart", salesChart);
        return res;
    }

    private Map<String, Object> buildPeriodKpi(List<Order> periodOrders) {
        BigDecimal sales = periodOrders.stream()
                .map(Order::getTotalAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        long count = periodOrders.size();
        BigDecimal aov = count > 0
                ? sales.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        long units = periodOrders.stream()
                .filter(o -> o.getOrderItems() != null)
                .flatMap(o -> o.getOrderItems().stream())
                .mapToLong(oi -> oi.getQuantity() != null ? oi.getQuantity() : 0L)
                .sum();
        long uniqueCustomers = periodOrders.stream()
                .map(Order::getUser)
                .filter(Objects::nonNull)
                .map(User::getUserId)
                .distinct()
                .count();

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("totalSales", sales);
        m.put("totalOrders", count);
        m.put("averageOrderValue", aov);
        m.put("unitsSold", units);
        m.put("uniqueCustomers", uniqueCustomers);
        return m;
    }

    private List<Map<String, Object>> rankProductsByWindow(List<Product> allProducts,
                                                             Map<Long, Long> unitsMap,
                                                             Map<Long, BigDecimal> revenueMap) {
        return allProducts.stream()
                .map(p -> {
                    Long pid = p.getProductId();
                    long sold = unitsMap.getOrDefault(pid, 0L);
                    BigDecimal rev = revenueMap.getOrDefault(pid, BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("productId", "P" + (1000 + pid));
                    m.put("id", pid);
                    m.put("name", p.getName());
                    m.put("type", p.getCategory() != null ? p.getCategory().getCategoryName() : "General");
                    m.put("price", p.getPrice());
                    m.put("totalSales", sold);
                    m.put("revenue", rev);
                    m.put("stock", p.getStock() != null ? p.getStock() : 0);
                    return m;
                })
                .sorted((a, b) -> {
                    int c = Long.compare((Long) b.get("totalSales"), (Long) a.get("totalSales"));
                    if (c != 0) return c;
                    c = ((BigDecimal) b.get("revenue")).compareTo((BigDecimal) a.get("revenue"));
                    if (c != 0) return c;
                    return Long.compare((Long) a.get("id"), (Long) b.get("id"));
                })
                .collect(Collectors.toList());
    }

    // =========================================================================
    // GLOBAL SEARCH
    // =========================================================================

    @Transactional(readOnly = true)
    public Map<String, Object> globalSearch(String rawQuery) {
        String q = rawQuery == null ? "" : rawQuery.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) {
            return Map.of("products", List.of(), "orders", List.of(), "customers", List.of());
        }

        List<Map<String, Object>> matchingProducts = productRepository.findAll().stream()
                .filter(p -> p.getName().toLowerCase(Locale.ROOT).contains(q)
                        || (p.getCategory() != null && p.getCategory().getCategoryName().toLowerCase(Locale.ROOT).contains(q))
                        || ("p" + (1000 + p.getProductId())).contains(q)
                        || String.valueOf(p.getProductId()).equals(q))
                .limit(10)
                .map(p -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", p.getProductId());
                    m.put("name", p.getName());
                    m.put("category", p.getCategory() != null ? p.getCategory().getCategoryName() : "General");
                    m.put("price", p.getPrice());
                    m.put("stock", p.getStock());
                    return m;
                }).collect(Collectors.toList());

        List<Map<String, Object>> matchingOrders = orderRepository.findAll().stream()
                .filter(o -> o.getOrderId().toLowerCase(Locale.ROOT).contains(q)
                        || (o.getUser() != null && o.getUser().getUsername().toLowerCase(Locale.ROOT).contains(q))
                        || (o.getCustomerEmail() != null && o.getCustomerEmail().toLowerCase(Locale.ROOT).contains(q)))
                .limit(10)
                .map(o -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("orderId", o.getOrderId());
                    m.put("customer", o.getUser() != null ? o.getUser().getUsername() : "customer");
                    m.put("totalAmount", o.getTotalAmount());
                    m.put("fulfillmentStatus", resolveFulfillmentStatus(o));
                    return m;
                }).collect(Collectors.toList());

        List<Map<String, Object>> matchingCustomers = userRepository.findAll().stream()
                .filter(u -> u.getRole() == Role.CUSTOMER)
                .filter(u -> u.getUsername().toLowerCase(Locale.ROOT).contains(q)
                        || (u.getEmail() != null && u.getEmail().toLowerCase(Locale.ROOT).contains(q)))
                .limit(10)
                .map(u -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("userId", u.getUserId());
                    m.put("username", u.getUsername());
                    m.put("email", u.getEmail());
                    return m;
                }).collect(Collectors.toList());

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("products", matchingProducts);
        res.put("orders", matchingOrders);
        res.put("customers", matchingCustomers);
        return res;
    }

    // =========================================================================
    // ORDERS, FULFILLMENT STATUS, RETURNS & REFUNDS
    // =========================================================================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getAllOrders() {
        return orderRepository.findAll().stream()
                .filter(o -> o.getCreatedAt() != null)
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .map(o -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("orderId", o.getOrderId());
                    m.put("date", o.getCreatedAt());
                    m.put("totalAmount", o.getTotalAmount());
                    m.put("status", o.getStatus().name());
                    m.put("fulfillmentStatus", resolveFulfillmentStatus(o));
                    m.put("returnStatus", o.getReturnStatus() != null ? o.getReturnStatus() : "NONE");
                    m.put("refundAmount", o.getRefundAmount());
                    m.put("paymentMethod", o.getPaymentMethod() != null ? o.getPaymentMethod() : "RAZORPAY");
                    m.put("paymentStatus", o.getPaymentStatus() != null ? o.getPaymentStatus() : o.getStatus().name());
                    m.put("customer", o.getUser() != null ? o.getUser().getUsername() : "customer");
                    m.put("customerEmail", o.getCustomerEmail() != null ? o.getCustomerEmail()
                            : (o.getUser() != null ? o.getUser().getEmail() : ""));
                    m.put("itemCount", o.getOrderItems() != null ? o.getOrderItems().size() : 0);
                    return m;
                }).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getOrderDetail(String orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found: " + orderId));
        return mapOrderDetail(order);
    }

    @Transactional
    public Map<String, Object> updateOrderFulfillmentStatus(String orderId, String nextStatus, String adminUsername) {
        String normalized = nextStatus == null ? "" : nextStatus.trim();
        Optional<String> matched = ALLOWED_FULFILLMENT_STATUSES.stream()
                .filter(s -> s.equalsIgnoreCase(normalized))
                .findFirst();
        if (matched.isEmpty()) {
            throw new IllegalArgumentException("Invalid order status. Allowed: " + ALLOWED_FULFILLMENT_STATUSES);
        }

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found: " + orderId));
        String prevStatus = resolveFulfillmentStatus(order);
        order.setFulfillmentStatus(matched.get());
        orderRepository.save(order);

        recordAudit(adminUsername, "ORDER_STATUS_CHANGE", "Order", orderId,
                "Order " + orderId + " status changed: " + prevStatus + " -> " + matched.get());

        return Map.of("orderId", orderId, "fulfillmentStatus", matched.get(), "message", "Order status updated to " + matched.get());
    }

    @Transactional
    public Map<String, Object> updateOrderReturnRefund(String orderId, String returnStatus,
                                                       String returnReason, BigDecimal refundAmount, String adminUsername) {
        String normalized = returnStatus == null ? "" : returnStatus.trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_RETURN_STATUSES.contains(normalized)) {
            throw new IllegalArgumentException("Invalid return status. Allowed: " + ALLOWED_RETURN_STATUSES);
        }
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found: " + orderId));

        order.setReturnStatus(normalized);
        if (returnReason != null) {
            order.setReturnReason(returnReason.trim());
        }
        if (refundAmount != null) {
            if (refundAmount.compareTo(BigDecimal.ZERO) < 0 || refundAmount.compareTo(order.getTotalAmount()) > 0) {
                throw new IllegalArgumentException("Refund amount must be between Rs. 0 and Rs. " + order.getTotalAmount());
            }
            order.setRefundAmount(refundAmount.setScale(2, RoundingMode.HALF_UP));
        }
        if ("REFUNDED".equals(normalized) && !"COD".equalsIgnoreCase(order.getPaymentMethod())) {
            order.setPaymentStatus("Refunded");
        }
        orderRepository.save(order);

        recordAudit(adminUsername, "RETURN_REFUND_CHANGE", "Order", orderId,
                "Return/refund updated for " + orderId + ": status=" + normalized
                        + (refundAmount != null ? ", refund=Rs. " + refundAmount : ""));

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("orderId", orderId);
        res.put("returnStatus", order.getReturnStatus());
        res.put("returnReason", order.getReturnReason());
        res.put("refundAmount", order.getRefundAmount());
        res.put("message", "Return & refund details updated");
        return res;
    }

    @Transactional(readOnly = true)
    public byte[] generateOrderInvoicePdf(String orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found: " + orderId));
        return paymentSlipPdfService.generateSlipPdf(order);
    }

    // =========================================================================
    // CATEGORIES
    // =========================================================================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getAdminCategories() {
        List<Product> allProducts = productRepository.findAll();
        return categoryRepository.findAll().stream().map(c -> {
            List<Product> catProducts = allProducts.stream()
                    .filter(p -> p.getCategory() != null && Objects.equals(p.getCategory().getCategoryId(), c.getCategoryId()))
                    .collect(Collectors.toList());
            long stockSum = catProducts.stream().mapToLong(p -> p.getStock() != null ? p.getStock() : 0).sum();
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("categoryId", c.getCategoryId());
            m.put("categoryName", c.getCategoryName());
            m.put("productCount", catProducts.size());
            m.put("totalStock", stockSum);
            return m;
        }).collect(Collectors.toList());
    }

    @Transactional
    public Category createCategory(String rawName, String adminUsername) {
        String name = rawName == null ? "" : rawName.trim();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("Category name is required");
        }
        if (categoryRepository.findByCategoryName(name).isPresent()) {
            throw new IllegalArgumentException("Category '" + name + "' already exists");
        }
        Category saved = categoryRepository.save(new Category(name));
        recordAudit(adminUsername, "CATEGORY_ADD", "Category", String.valueOf(saved.getCategoryId()),
                "Created category '" + saved.getCategoryName() + "'");
        return saved;
    }

    // =========================================================================
    // REVIEW MODERATION
    // =========================================================================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getReviewsForModeration(boolean verifiedOnly) {
        return productReviewRepository.findAllByOrderByCreatedAtDesc().stream()
                .filter(r -> !verifiedOnly || r.isVerifiedPurchase())
                .map(r -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", r.getId());
                    m.put("productId", r.getProduct() != null ? r.getProduct().getProductId() : null);
                    m.put("productName", r.getProduct() != null ? r.getProduct().getName() : "");
                    m.put("reviewerName", r.getReviewerName());
                    m.put("rating", r.getRating());
                    m.put("title", r.getTitle());
                    m.put("comment", r.getComment());
                    m.put("verifiedPurchase", r.isVerifiedPurchase());
                    m.put("hiddenByAdmin", r.isHiddenByAdmin());
                    m.put("createdAt", r.getCreatedAt());
                    return m;
                }).collect(Collectors.toList());
    }

    @Transactional
    public Map<String, Object> setReviewVisibility(Long reviewId, boolean hidden, String adminUsername) {
        ProductReview review = productReviewRepository.findById(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("Review not found: " + reviewId));
        review.setHiddenByAdmin(hidden);
        productReviewRepository.save(review);

        recordAudit(adminUsername, "REVIEW_MODERATION", "ProductReview", String.valueOf(reviewId),
                (hidden ? "Hid" : "Approved") + " review #" + reviewId + " by " + review.getReviewerName());

        return Map.of("reviewId", reviewId, "hiddenByAdmin", hidden,
                "message", hidden ? "Review hidden from storefront" : "Review approved and visible");
    }

    // =========================================================================
    // COUPON MANAGEMENT
    // =========================================================================

    @Transactional(readOnly = true)
    public List<Coupon> getAllCoupons() {
        return couponRepository.findAll();
    }

    @Transactional
    public Coupon saveOrUpdateCoupon(Long id, Map<String, Object> payload, String adminUsername) {
        String code = payload.get("code") != null ? payload.get("code").toString().trim().toUpperCase(Locale.ROOT) : "";
        if (code.isEmpty()) throw new IllegalArgumentException("Coupon code is required");

        String discountType = payload.get("discountType") != null
                ? payload.get("discountType").toString().trim().toUpperCase(Locale.ROOT)
                : "PERCENT";
        if (!List.of("PERCENT", "FLAT").contains(discountType)) {
            throw new IllegalArgumentException("Discount type must be PERCENT or FLAT");
        }

        BigDecimal discountValue = new BigDecimal(payload.get("discountValue").toString());
        BigDecimal minOrderAmount = payload.get("minOrderAmount") != null && !payload.get("minOrderAmount").toString().isBlank()
                ? new BigDecimal(payload.get("minOrderAmount").toString())
                : BigDecimal.ZERO;
        BigDecimal maxDiscountAmount = payload.get("maxDiscountAmount") != null && !payload.get("maxDiscountAmount").toString().isBlank()
                ? new BigDecimal(payload.get("maxDiscountAmount").toString())
                : null;
        boolean active = payload.get("active") == null || Boolean.parseBoolean(payload.get("active").toString());
        boolean firstOrderOnly = payload.get("firstOrderOnly") != null && Boolean.parseBoolean(payload.get("firstOrderOnly").toString());
        String description = payload.get("description") != null ? payload.get("description").toString().trim() : "";

        Coupon coupon = id != null
                ? couponRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Coupon not found"))
                : new Coupon();

        coupon.setCode(code);
        coupon.setDiscountType(discountType);
        coupon.setDiscountValue(discountValue);
        coupon.setMinOrderAmount(minOrderAmount);
        coupon.setMaxDiscountAmount(maxDiscountAmount);
        coupon.setActive(active);
        coupon.setFirstOrderOnly(firstOrderOnly);
        coupon.setDescription(description);

        Coupon saved = couponRepository.save(coupon);
        recordAudit(adminUsername, "COUPON_CHANGE", "Coupon", saved.getCode(),
                (id != null ? "Updated" : "Created") + " coupon " + saved.getCode()
                        + " (" + saved.getDiscountType() + " " + saved.getDiscountValue()
                        + (saved.isFirstOrderOnly() ? ", First-Order Only" : "") + ")");
        return saved;
    }

    @Transactional
    public void deleteCoupon(Long id, String adminUsername) {
        Coupon c = couponRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Coupon not found"));
        String code = c.getCode();
        couponRepository.delete(c);
        recordAudit(adminUsername, "COUPON_CHANGE", "Coupon", code, "Deleted coupon " + code);
    }

    // =========================================================================
    // HELP SETTINGS & PAYMENTS SETTINGS (TEST MODE ONLY)
    // =========================================================================

    @Transactional
    public Map<String, Object> getStoreSettingsPayload() {
        StoreSettings s = getOrCreateSettings();
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("storeName", s.getStoreName());
        res.put("supportPhone", s.getSupportPhone());
        res.put("supportEmail", s.getSupportEmail());
        res.put("supportHours", s.getSupportHours());
        res.put("razorpayTestKeyId", s.getRazorpayTestKeyId());
        res.put("razorpayMode", "TEST");
        res.put("livePaymentBlockedMessage", "Live payment blocked until KYC is complete.");
        res.put("updatedAt", s.getUpdatedAt());
        return res;
    }

    @Transactional
    public Map<String, Object> updateHelpSettings(Map<String, String> payload, String adminUsername) {
        StoreSettings s = getOrCreateSettings();
        if (payload.get("storeName") != null && !payload.get("storeName").isBlank()) {
            s.setStoreName(payload.get("storeName").trim());
        }
        if (payload.get("supportPhone") != null) {
            s.setSupportPhone(payload.get("supportPhone").trim());
        }
        if (payload.get("supportEmail") != null) {
            s.setSupportEmail(payload.get("supportEmail").trim());
        }
        if (payload.get("supportHours") != null) {
            s.setSupportHours(payload.get("supportHours").trim());
        }
        storeSettingsRepository.save(s);

        recordAudit(adminUsername, "SETTINGS_CHANGE", "StoreSettings", "HELP",
                "Updated Help Settings (Phone: " + s.getSupportPhone() + ", Email: " + s.getSupportEmail() + ")");
        return getStoreSettingsPayload();
    }

    @Transactional
    public Map<String, Object> updatePaymentTestKey(Map<String, String> payload, String adminUsername) {
        if (payload.containsKey("keySecret") || payload.containsKey("razorpayKeySecret")) {
            throw new IllegalArgumentException("Razorpay Key Secret must not be submitted in Admin UI. Configure secrets via server environment variables only.");
        }
        String testKeyId = payload.get("razorpayTestKeyId") != null ? payload.get("razorpayTestKeyId").trim() : "";
        if (!testKeyId.startsWith("rzp_test_")) {
            throw new IllegalArgumentException("Only Razorpay Test Key IDs starting with 'rzp_test_' are allowed. Live payment blocked until KYC is complete.");
        }
        StoreSettings s = getOrCreateSettings();
        s.setRazorpayTestKeyId(testKeyId);
        storeSettingsRepository.save(s);

        recordAudit(adminUsername, "SETTINGS_CHANGE", "StoreSettings", "PAYMENTS_TEST",
                "Updated Razorpay Test Key ID: " + testKeyId);
        return getStoreSettingsPayload();
    }

    // =========================================================================
    // DOWNLOAD REPORTS (CSV / PDF) & AUDIT LOG
    // =========================================================================

    @Transactional
    public byte[] exportReportAndLog(String format, String scope, String adminUsername) {
        String cleanFormat = "pdf".equalsIgnoreCase(format) ? "PDF" : "CSV";
        String cleanScope = (scope == null || scope.isBlank()) ? "Store Overview" : scope.trim();
        Map<String, Object> overview = getDashboardOverview();

        String summary = String.format("Sales: Rs. %s | Orders: %s | Customers: %s | SKUs: %s | Stock: %s",
                overview.get("totalSales"), overview.get("totalOrders"), overview.get("totalCustomers"),
                overview.get("totalSkus"), overview.get("totalStock"));
        adminReportLogRepository.save(new AdminReportLog(cleanFormat, cleanScope, adminUsername, summary));

        if ("PDF".equals(cleanFormat)) {
            return paymentSlipPdfService.generateAdminOverviewPdf(overview, adminUsername);
        }
        return buildOverviewCsv(overview).getBytes(StandardCharsets.UTF_8);
    }

    @Transactional(readOnly = true)
    public List<AdminReportLog> getReportLogs() {
        return adminReportLogRepository.findTop50ByOrderByCreatedAtDesc();
    }

    @Transactional(readOnly = true)
    public List<AdminAuditLog> getAuditLogs() {
        return adminAuditLogRepository.findTop100ByOrderByCreatedAtDesc();
    }

    // =========================================================================
    // ADMIN ORDER NOTIFICATIONS
    // =========================================================================

    @Transactional(readOnly = true)
    public Map<String, Object> getAdminNotifications() {
        long unreadCount = adminNotificationRepository.countByReadByAdminFalse();
        List<Map<String, Object>> items = adminNotificationRepository.findTop30ByOrderByCreatedAtDesc()
                .stream()
                .map(n -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", n.getId());
                    m.put("orderId", n.getOrderId());
                    m.put("customerUsername", n.getCustomerUsername());
                    m.put("customerEmail", n.getCustomerEmail());
                    m.put("customerPhone", n.getCustomerPhone());
                    m.put("totalAmount", n.getTotalAmount());
                    m.put("paymentMethod", n.getPaymentMethod());
                    m.put("itemCount", n.getItemCount());
                    m.put("title", n.getTitle());
                    m.put("message", n.getMessage());
                    m.put("readByAdmin", n.isReadByAdmin());
                    m.put("createdAt", n.getCreatedAt());
                    return m;
                })
                .collect(Collectors.toList());
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("unreadCount", unreadCount);
        res.put("notifications", items);
        return res;
    }

    @Transactional
    public Map<String, Object> markNotificationRead(Long id) {
        AdminNotification n = adminNotificationRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Notification not found: " + id));
        n.setReadByAdmin(true);
        adminNotificationRepository.save(n);
        return getAdminNotifications();
    }

    @Transactional
    public Map<String, Object> markAllNotificationsRead() {
        List<AdminNotification> unread = adminNotificationRepository.findByReadByAdminFalse();
        for (AdminNotification n : unread) {
            n.setReadByAdmin(true);
        }
        adminNotificationRepository.saveAll(unread);
        return getAdminNotifications();
    }

    // =========================================================================
    // EXISTING PERIOD BUSINESS REPORTS (PRESERVED)
    // =========================================================================

    @Transactional(readOnly = true)
    public BusinessReportResponse getDailyReport(LocalDate date) {
        LocalDateTime start = date.atStartOfDay();
        LocalDateTime end = date.atTime(LocalTime.MAX);
        return buildReport("Daily (" + date + ")", start, end);
    }

    @Transactional(readOnly = true)
    public BusinessReportResponse getMonthlyReport(int year, int month) {
        YearMonth ym = YearMonth.of(year, month);
        LocalDateTime start = ym.atDay(1).atStartOfDay();
        LocalDateTime end = ym.atEndOfMonth().atTime(LocalTime.MAX);
        return buildReport("Monthly (" + ym + ")", start, end);
    }

    @Transactional(readOnly = true)
    public BusinessReportResponse getYearlyReport(int year) {
        LocalDateTime start = LocalDate.of(year, 1, 1).atStartOfDay();
        LocalDateTime end = LocalDate.of(year, 12, 31).atTime(LocalTime.MAX);
        return buildReport("Yearly (" + year + ")", start, end);
    }

    @Transactional(readOnly = true)
    public BusinessReportResponse getOverallReport() {
        List<Object[]> rows = orderItemRepository.getOverallCategorySales(OrderStatus.SUCCESS);
        return formatReport("Overall (All Time)", rows);
    }

    // =========================================================================
    // INTERNAL HELPERS
    // =========================================================================

    private BusinessReportResponse buildReport(String period, LocalDateTime start, LocalDateTime end) {
        List<Object[]> rows = orderItemRepository.getCategorySalesBetweenDates(OrderStatus.SUCCESS, start, end);
        return formatReport(period, rows);
    }

    private BusinessReportResponse formatReport(String period, List<Object[]> rows) {
        List<BusinessReportResponse.CategoryBreakdown> breakdowns = new ArrayList<>();
        BigDecimal totalRevenue = BigDecimal.ZERO;
        long totalItems = 0;

        for (Object[] row : rows) {
            String catName = (String) row[0];
            Long count = ((Number) row[1]).longValue();
            BigDecimal rev = (BigDecimal) row[2];

            breakdowns.add(new BusinessReportResponse.CategoryBreakdown(catName, count, rev));
            totalRevenue = totalRevenue.add(rev != null ? rev : BigDecimal.ZERO);
            totalItems += count;
        }

        return new BusinessReportResponse(period, totalRevenue, totalItems, breakdowns);
    }

    private StoreSettings getOrCreateSettings() {
        return storeSettingsRepository.findById(1L).orElseGet(() -> storeSettingsRepository.save(new StoreSettings()));
    }

    private void recordAudit(String adminUsername, String actionType, String targetEntity, String targetId, String details) {
        String actor = (adminUsername == null || adminUsername.isBlank()) ? "admin" : adminUsername;
        adminAuditLogRepository.save(new AdminAuditLog(actor, actionType, targetEntity, targetId, details));
    }

    private String resolveFulfillmentStatus(Order o) {
        if (o.getFulfillmentStatus() != null && !o.getFulfillmentStatus().isBlank()) {
            return o.getFulfillmentStatus();
        }
        if (o.getStatus() == OrderStatus.FAILED) return "Cancelled";
        return "Placed";
    }

    private Map<String, Integer> parseOrInitSizeStock(Product product) {
        return productSizeService.getSizeStockMap(product);
    }

    private Map<String, Object> mapOrderDetail(Order o) {
        List<Map<String, Object>> items = new ArrayList<>();
        if (o.getOrderItems() != null) {
            for (OrderItem oi : o.getOrderItems()) {
                Map<String, Object> im = new LinkedHashMap<>();
                im.put("productId", oi.getProduct() != null ? oi.getProduct().getProductId() : null);
                im.put("productName", oi.getProduct() != null ? oi.getProduct().getName() : "Apparel");
                im.put("size", oi.getSize() != null ? oi.getSize() : "M");
                im.put("quantity", oi.getQuantity());
                im.put("pricePerUnit", oi.getPricePerUnit());
                im.put("totalPrice", oi.getTotalPrice());
                items.add(im);
            }
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("orderId", o.getOrderId());
        m.put("createdAt", o.getCreatedAt());
        m.put("customer", o.getUser() != null ? o.getUser().getUsername() : "customer");
        m.put("customerEmail", o.getCustomerEmail() != null ? o.getCustomerEmail() : (o.getUser() != null ? o.getUser().getEmail() : ""));
        m.put("status", o.getStatus().name());
        m.put("fulfillmentStatus", resolveFulfillmentStatus(o));
        m.put("paymentMethod", o.getPaymentMethod());
        m.put("paymentStatus", o.getPaymentStatus());
        m.put("subtotalAmount", o.getSubtotalAmount());
        m.put("discountAmount", o.getDiscountAmount());
        m.put("shippingAmount", o.getShippingAmount());
        m.put("totalAmount", o.getTotalAmount());
        m.put("couponCode", o.getCouponCode());
        m.put("returnStatus", o.getReturnStatus() != null ? o.getReturnStatus() : "NONE");
        m.put("returnReason", o.getReturnReason());
        m.put("refundAmount", o.getRefundAmount());
        m.put("shippingName", o.getShippingName());
        m.put("shippingPhone", o.getShippingPhone());
        m.put("shippingPinCode", o.getShippingPinCode());
        m.put("shippingArea", o.getShippingArea());
        m.put("shippingDistrict", o.getShippingDistrict());
        m.put("shippingState", o.getShippingState());
        m.put("shippingFullAddress", o.getShippingFullAddress());
        m.put("items", items);
        return m;
    }

    private String formatAddressSummary(SavedAddress a) {
        return a.getFullAddress()
                + (a.getArea() != null && !a.getArea().isBlank() ? ", " + a.getArea() : "")
                + ", " + a.getDistrict() + ", " + a.getState() + " - " + a.getPinCode();
    }

    private Map<String, Object> buildSalesChartData(List<Order> activeOrders) {
        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);
        LocalDate weekStart = today.minusDays(6);
        YearMonth currentMonth = YearMonth.now();

        BigDecimal todaySales = BigDecimal.ZERO;
        BigDecimal yesterdaySales = BigDecimal.ZERO;
        BigDecimal thisWeekSales = BigDecimal.ZERO;
        BigDecimal thisMonthSales = BigDecimal.ZERO;

        Map<LocalDate, BigDecimal> dailyMap = new LinkedHashMap<>();
        Map<LocalDate, Long> dailyCountMap = new LinkedHashMap<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            dailyMap.put(d, BigDecimal.ZERO);
            dailyCountMap.put(d, 0L);
        }

        for (Order o : activeOrders) {
            if (o.getCreatedAt() == null || o.getTotalAmount() == null) continue;
            LocalDate d = o.getCreatedAt().toLocalDate();
            BigDecimal amt = o.getTotalAmount();

            if (d.equals(today)) todaySales = todaySales.add(amt);
            if (d.equals(yesterday)) yesterdaySales = yesterdaySales.add(amt);
            if (!d.isBefore(weekStart) && !d.isAfter(today)) thisWeekSales = thisWeekSales.add(amt);
            if (YearMonth.from(d).equals(currentMonth)) thisMonthSales = thisMonthSales.add(amt);

            if (dailyMap.containsKey(d)) {
                dailyMap.put(d, dailyMap.get(d).add(amt));
                dailyCountMap.put(d, dailyCountMap.get(d) + 1);
            }
        }

        List<Map<String, Object>> sevenDaySeries = new ArrayList<>();
        for (Map.Entry<LocalDate, BigDecimal> entry : dailyMap.entrySet()) {
            Map<String, Object> point = new LinkedHashMap<>();
            point.put("label", entry.getKey().getMonthValue() + "/" + entry.getKey().getDayOfMonth());
            point.put("sales", entry.getValue().setScale(2, RoundingMode.HALF_UP));
            point.put("orders", dailyCountMap.getOrDefault(entry.getKey(), 0L));
            sevenDaySeries.add(point);
        }

        Map<String, Object> chart = new LinkedHashMap<>();
        chart.put("todaySales", todaySales.setScale(2, RoundingMode.HALF_UP));
        chart.put("yesterdaySales", yesterdaySales.setScale(2, RoundingMode.HALF_UP));
        chart.put("thisWeekSales", thisWeekSales.setScale(2, RoundingMode.HALF_UP));
        chart.put("thisMonthSales", thisMonthSales.setScale(2, RoundingMode.HALF_UP));
        chart.put("sevenDaySeries", sevenDaySeries);
        return chart;
    }

    @SuppressWarnings("unchecked")
    private String buildOverviewCsv(Map<String, Object> overview) {
        StringBuilder sb = new StringBuilder();
        sb.append("Section,Metric,Value\n");
        sb.append("KPI,Total Sales,Rs. ").append(overview.get("totalSales")).append("\n");
        sb.append("KPI,Total Orders,").append(overview.get("totalOrders")).append("\n");
        sb.append("KPI,Customers,").append(overview.get("totalCustomers")).append("\n");
        sb.append("KPI,Average Order Value,Rs. ").append(overview.get("averageOrderValue")).append("\n");
        sb.append("KPI,Total SKUs,").append(overview.get("totalSkus")).append("\n");
        sb.append("KPI,Total Stock Items,").append(overview.get("totalStock")).append("\n");
        sb.append("KPI,Low Stock Items,").append(overview.get("lowStockCount")).append("\n");
        sb.append("KPI,Out of Stock Items,").append(overview.get("outOfStockCount")).append("\n\n");

        sb.append("Category Stock Distribution,Category,Stock\n");
        Map<String, Long> cats = (Map<String, Long>) overview.get("categoryDistribution");
        if (cats != null) {
            cats.forEach((k, v) -> sb.append("Category,\"").append(k.replace("\"", "\"\"")).append("\",").append(v).append("\n"));
        }

        sb.append("\nRanked Products (Most Sold to Least Sold),Name,Category,Price,SoldUnits,Stock\n");
        List<Map<String, Object>> ranked = (List<Map<String, Object>>) overview.get("rankedProducts");
        if (ranked != null) {
            for (Map<String, Object> p : ranked) {
                sb.append("Product,\"")
                        .append(String.valueOf(p.get("name")).replace("\"", "\"\"")).append("\",")
                        .append(p.get("type")).append(",")
                        .append(p.get("price")).append(",")
                        .append(p.get("totalSales")).append(",")
                        .append(p.get("stock")).append("\n");
            }
        }
        return sb.toString();
    }
}
