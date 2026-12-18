package com.urbanthreads.ecommerce.service;

import com.urbanthreads.ecommerce.dto.AddToCartRequest;
import com.urbanthreads.ecommerce.dto.CartItemResponse;
import com.urbanthreads.ecommerce.dto.CartResponse;
import com.urbanthreads.ecommerce.dto.UpdateCartRequest;
import com.urbanthreads.ecommerce.entity.CartItem;
import com.urbanthreads.ecommerce.entity.Product;
import com.urbanthreads.ecommerce.entity.ProductImage;
import com.urbanthreads.ecommerce.entity.User;
import com.urbanthreads.ecommerce.repository.CartItemRepository;
import com.urbanthreads.ecommerce.repository.ProductRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class CartService {

    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final AuthService authService;
    private final ProductSizeService productSizeService;

    @Value("${app.shipping.fixed-charge:99.00}")
    private BigDecimal shippingCharge;

    @Value("${app.shipping.free-threshold:1999.00}")
    private BigDecimal freeShippingThreshold;

    public CartService(CartItemRepository cartItemRepository,
                       ProductRepository productRepository,
                       AuthService authService,
                       ProductSizeService productSizeService) {
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
        this.authService = authService;
        this.productSizeService = productSizeService;
    }

    @Transactional(readOnly = true)
    public Integer getCartCount(String username) {
        User user = authService.getUserByUsername(username);
        return cartItemRepository.sumQuantityByUserId(user.getUserId());
    }

    @Transactional(readOnly = true)
    public CartResponse getCart(String username) {
        User user = authService.getUserByUsername(username);
        List<CartItem> cartItems = cartItemRepository.findByUser_UserId(user.getUserId());

        List<CartItemResponse> itemResponses = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        int totalProducts = 0;

        for (CartItem item : cartItems) {
            Product product = item.getProduct();
            BigDecimal unitPrice = product.getPrice();
            BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(item.getQuantity())).setScale(2, RoundingMode.HALF_UP);
            subtotal = subtotal.add(lineTotal);
            totalProducts += item.getQuantity();

            String firstImg = (product.getImages() != null && !product.getImages().isEmpty())
                    ? product.getImages().get(0).getImageUrl()
                    : "https://images.unsplash.com/photo-1523381210434-271e8be1f52b?auto=format&fit=crop&w=800&q=80";

            itemResponses.add(new CartItemResponse(
                    product.getProductId(),
                    product.getName(),
                    firstImg,
                    unitPrice,
                    item.getQuantity(),
                    item.getSize(),
                    lineTotal
            ));
        }

        // Apply shipping rule
        BigDecimal shipping = BigDecimal.ZERO;
        if (!cartItems.isEmpty() && subtotal.compareTo(freeShippingThreshold) < 0) {
            shipping = shippingCharge;
        }

        BigDecimal grandTotal = subtotal.add(shipping).setScale(2, RoundingMode.HALF_UP);

        return new CartResponse(itemResponses, subtotal, shipping, totalProducts, grandTotal);
    }

    @Transactional
    public void addToCart(String username, AddToCartRequest request) {
        User user = authService.getUserByUsername(username);
        Product product = productRepository.findById(request.getProductId())
                .orElseThrow(() -> new IllegalArgumentException("Product not found"));

        int qtyToAdd = request.getQuantity() != null ? request.getQuantity() : 1;
        String resolvedSize = resolveSize(request.getSize(), product);

        Optional<CartItem> existingItemOpt = cartItemRepository.findByUser_UserIdAndProduct_ProductIdAndSize(
                user.getUserId(), product.getProductId(), resolvedSize);
        int sizeAvailable = productSizeService.getAvailableStockForSize(product, resolvedSize);
        int effectiveMax = Math.min(product.getStock(), sizeAvailable);

        if (existingItemOpt.isPresent()) {
            CartItem existing = existingItemOpt.get();
            int newQuantity = existing.getQuantity() + qtyToAdd;

            if (newQuantity > effectiveMax) {
                throw new IllegalArgumentException("Cannot add more. Available stock for size " + resolvedSize + " is only " + effectiveMax);
            }
            existing.setQuantity(newQuantity);
            cartItemRepository.save(existing);
        } else {
            if (qtyToAdd > effectiveMax) {
                throw new IllegalArgumentException("Requested quantity exceeds available stock for size " + resolvedSize + " (" + effectiveMax + ")");
            }
            CartItem newItem = new CartItem(user, product, qtyToAdd, resolvedSize);
            cartItemRepository.save(newItem);
        }
    }

    @Transactional
    public void updateCart(String username, UpdateCartRequest request) {
        User user = authService.getUserByUsername(username);
        Optional<CartItem> cartItemOpt = (request.getSize() != null && !request.getSize().isBlank())
                ? cartItemRepository.findByUser_UserIdAndProduct_ProductIdAndSize(user.getUserId(), request.getProductId(), request.getSize().trim())
                : cartItemRepository.findByUser_UserIdAndProduct_ProductId(user.getUserId(), request.getProductId());
        CartItem cartItem = cartItemOpt
                .orElseThrow(() -> new IllegalArgumentException("Item not found in cart"));

        if (request.getQuantity() == null || request.getQuantity() <= 0) {
            // Decreasing to 0 removes the row
            cartItemRepository.delete(cartItem);
            return;
        }

        Product product = cartItem.getProduct();
        int sizeAvailable = productSizeService.getAvailableStockForSize(product, cartItem.getSize());
        int effectiveMax = Math.min(product.getStock(), sizeAvailable);
        if (request.getQuantity() > effectiveMax) {
            throw new IllegalArgumentException("Quantity cannot exceed available stock for size " + cartItem.getSize() + " (" + effectiveMax + ")");
        }

        cartItem.setQuantity(request.getQuantity());
        cartItemRepository.save(cartItem);
    }

    @Transactional
    public void removeFromCart(String username, Long productId, String size) {
        User user = authService.getUserByUsername(username);
        if (size != null && !size.isBlank()) {
            cartItemRepository.deleteByUser_UserIdAndProduct_ProductIdAndSize(user.getUserId(), productId, size.trim());
        } else {
            cartItemRepository.deleteByUser_UserIdAndProduct_ProductId(user.getUserId(), productId);
        }
    }

    private String resolveSize(String requestedSize, Product product) {
        if (requestedSize != null && !requestedSize.isBlank()) {
            return requestedSize.trim();
        }
        String cat = product.getCategory() != null ? product.getCategory().getCategoryName() : "";
        return "Kids".equalsIgnoreCase(cat) ? "6-7Y" : "M";
    }
}
