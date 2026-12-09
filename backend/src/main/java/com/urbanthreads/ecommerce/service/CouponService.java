package com.urbanthreads.ecommerce.service;

import com.urbanthreads.ecommerce.dto.CartResponse;
import com.urbanthreads.ecommerce.entity.Coupon;
import com.urbanthreads.ecommerce.entity.OrderStatus;
import com.urbanthreads.ecommerce.entity.User;
import com.urbanthreads.ecommerce.repository.CouponRepository;
import com.urbanthreads.ecommerce.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class CouponService {

    private final CouponRepository couponRepository;
    private final CartService cartService;
    private final OrderRepository orderRepository;
    private final AuthService authService;

    public CouponService(CouponRepository couponRepository,
                         CartService cartService,
                         OrderRepository orderRepository,
                         AuthService authService) {
        this.couponRepository = couponRepository;
        this.cartService = cartService;
        this.orderRepository = orderRepository;
        this.authService = authService;
    }

    @Transactional(readOnly = true)
    public List<Coupon> getActiveCoupons() {
        return couponRepository.findByActiveTrueOrderByMinOrderAmountAsc();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> applyCouponToCart(String username, String rawCode) {
        CartResponse cart = cartService.getCart(username);
        if (cart.getItems() == null || cart.getItems().isEmpty()) {
            throw new IllegalArgumentException("Your cart is empty. Add items before applying a coupon.");
        }

        User user = authService.getUserByUsername(username);
        CouponEvaluation eval = evaluateCoupon(rawCode, cart.getSubtotal(), user);
        BigDecimal finalTotal = cart.getTotal().subtract(eval.discountAmount());
        if (finalTotal.compareTo(BigDecimal.ONE) < 0) {
            finalTotal = BigDecimal.ONE;
        }
        finalTotal = finalTotal.setScale(2, RoundingMode.HALF_UP);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("valid", true);
        res.put("code", eval.code());
        res.put("description", eval.description());
        res.put("subtotal", cart.getSubtotal());
        res.put("shipping", cart.getShipping());
        res.put("discountAmount", eval.discountAmount());
        res.put("finalTotal", finalTotal);
        res.put("message", "Coupon " + eval.code() + " applied! You saved ₹" + eval.discountAmount());
        return res;
    }

    @Transactional(readOnly = true)
    public CouponEvaluation evaluateCoupon(String rawCode, BigDecimal subtotal) {
        return evaluateCoupon(rawCode, subtotal, null);
    }

    @Transactional(readOnly = true)
    public CouponEvaluation evaluateCoupon(String rawCode, BigDecimal subtotal, User user) {
        if (rawCode == null || rawCode.trim().isEmpty()) {
            throw new IllegalArgumentException("Please enter a coupon code");
        }
        String code = rawCode.trim().toUpperCase();
        Coupon coupon = couponRepository.findByCodeIgnoreCase(code)
                .orElseThrow(() -> new IllegalArgumentException("Invalid coupon code: " + code));

        if (!coupon.isActive()) {
            throw new IllegalArgumentException("This coupon code has expired or is inactive");
        }

        if (coupon.isFirstOrderOnly() && user != null) {
            long priorOrders = orderRepository.findByUser_UserIdAndStatusOrderByCreatedAtDesc(user.getUserId(), OrderStatus.SUCCESS)
                    .stream()
                    .filter(o -> !"Cancelled".equalsIgnoreCase(o.getFulfillmentStatus()))
                    .count();
            if (priorOrders > 0) {
                throw new IllegalArgumentException(coupon.getCode() + " is valid only on your 1st ShopKart order");
            }
        }

        if (subtotal.compareTo(coupon.getMinOrderAmount()) < 0) {
            throw new IllegalArgumentException(
                    "Minimum order subtotal of ₹" + coupon.getMinOrderAmount().setScale(0, RoundingMode.CEILING)
                            + " required for " + coupon.getCode());
        }

        BigDecimal discount;
        if ("PERCENT".equalsIgnoreCase(coupon.getDiscountType())) {
            discount = subtotal.multiply(coupon.getDiscountValue())
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            if (coupon.getMaxDiscountAmount() != null && discount.compareTo(coupon.getMaxDiscountAmount()) > 0) {
                discount = coupon.getMaxDiscountAmount();
            }
        } else {
            discount = coupon.getDiscountValue();
        }

        BigDecimal maxAllowed = subtotal.subtract(BigDecimal.ONE).max(BigDecimal.ZERO);
        if (discount.compareTo(maxAllowed) > 0) {
            discount = maxAllowed;
        }
        discount = discount.setScale(2, RoundingMode.HALF_UP);

        return new CouponEvaluation(coupon.getCode(), coupon.getDescription(), discount);
    }

    public record CouponEvaluation(String code, String description, BigDecimal discountAmount) {}
}
