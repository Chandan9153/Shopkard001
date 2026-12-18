package com.urbanthreads.ecommerce.service;

import com.urbanthreads.ecommerce.dto.OrderItemResponse;
import com.urbanthreads.ecommerce.dto.OrderResponse;
import com.urbanthreads.ecommerce.entity.Order;
import com.urbanthreads.ecommerce.entity.OrderItem;
import com.urbanthreads.ecommerce.entity.OrderStatus;
import com.urbanthreads.ecommerce.entity.Product;
import com.urbanthreads.ecommerce.entity.User;
import com.urbanthreads.ecommerce.repository.OrderRepository;
import com.urbanthreads.ecommerce.repository.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orderRepository;
    private final AuthService authService;
    private final PaymentSlipPdfService paymentSlipPdfService;
    private final EmailService emailService;
    private final ProductRepository productRepository;
    private final ProductSizeService productSizeService;

    public OrderService(OrderRepository orderRepository,
                        AuthService authService,
                        PaymentSlipPdfService paymentSlipPdfService,
                        EmailService emailService,
                        ProductRepository productRepository,
                        ProductSizeService productSizeService) {
        this.orderRepository = orderRepository;
        this.authService = authService;
        this.paymentSlipPdfService = paymentSlipPdfService;
        this.emailService = emailService;
        this.productRepository = productRepository;
        this.productSizeService = productSizeService;
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getCustomerOrders(String username) {
        User user = authService.getUserByUsername(username);

        List<Order> orders = orderRepository.findByUser_UserIdAndStatusOrderByCreatedAtDesc(
                user.getUserId(), OrderStatus.SUCCESS);

        return orders.stream().map(order -> {
            List<OrderItemResponse> itemResponses = new ArrayList<>();
            if (order.getOrderItems() != null) {
                for (OrderItem item : order.getOrderItems()) {
                    String img = (item.getProduct().getImages() != null && !item.getProduct().getImages().isEmpty())
                            ? item.getProduct().getImages().get(0).getImageUrl()
                            : "https://images.unsplash.com/photo-1523381210434-271e8be1f52b?auto=format&fit=crop&w=800&q=80";

                    itemResponses.add(new OrderItemResponse(
                            item.getId(),
                            item.getProduct().getProductId(),
                            item.getProduct().getName(),
                            item.getProduct().getDescription(),
                            img,
                            item.getQuantity(),
                            item.getSize(),
                            item.getPricePerUnit(),
                            item.getTotalPrice()
                    ));
                }
            }

            boolean isCod = "COD".equalsIgnoreCase(order.getPaymentMethod());
            String payStatus = order.getPaymentStatus() != null
                    ? order.getPaymentStatus()
                    : (isCod ? "COD - Pay at Delivery" : "Paid");

            OrderResponse dto = new OrderResponse(
                    order.getOrderId(),
                    order.getCreatedAt(),
                    order.getTotalAmount(),
                    order.getSubtotalAmount(),
                    order.getShippingAmount(),
                    order.getStatus().name(),
                    order.getPaymentMethod() != null ? order.getPaymentMethod() : "RAZORPAY",
                    payStatus,
                    order.getCustomerEmail() != null ? order.getCustomerEmail() : user.getEmail(),
                    order.getCouponCode(),
                    order.getDiscountAmount(),
                    order.getEstimatedDeliveryDate() != null
                            ? order.getEstimatedDeliveryDate()
                            : (order.getCreatedAt() != null ? order.getCreatedAt().toLocalDate().plusDays(4) : null),
                    order.getSlipEmailStatus() != null ? order.getSlipEmailStatus() : "PENDING",
                    order.getSlipEmailError(),
                    itemResponses
            );
            dto.setShippingName(order.getShippingName());
            dto.setShippingPhone(order.getShippingPhone());
            dto.setShippingPinCode(order.getShippingPinCode());
            dto.setShippingArea(order.getShippingArea());
            dto.setShippingDistrict(order.getShippingDistrict());
            dto.setShippingState(order.getShippingState());
            dto.setShippingCountry(order.getShippingCountry());
            dto.setShippingFullAddress(order.getShippingFullAddress());
            dto.setFulfillmentStatus(order.getFulfillmentStatus() != null ? order.getFulfillmentStatus() : "Placed");
            dto.setReturnStatus(order.getReturnStatus() != null ? order.getReturnStatus() : "NONE");
            dto.setReturnReason(order.getReturnReason());
            dto.setRefundAmount(order.getRefundAmount());
            return dto;
        }).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public byte[] generateSlipPdfForUser(String username, String orderId) {
        Order order = findConfirmedOrderForUser(username, orderId);
        return paymentSlipPdfService.generateSlipPdf(order);
    }

    @Transactional
    public Map<String, Object> resendSlipForUser(String username, String orderId) {
        Order order = findConfirmedOrderForUser(username, orderId);
        if (order.getCustomerEmail() == null || order.getCustomerEmail().isBlank()) {
            order.setCustomerEmail(order.getUser().getEmail());
        }

        byte[] pdfBytes = paymentSlipPdfService.generateSlipPdf(order);
        try {
            emailService.sendPaymentSlipEmail(order, pdfBytes);
            order.setSlipEmailStatus("SENT");
            order.setSlipEmailError(null);
            orderRepository.save(order);

            Map<String, Object> ok = new LinkedHashMap<>();
            ok.put("orderId", order.getOrderId());
            ok.put("slipEmailStatus", "SENT");
            ok.put("message", "Payment slip sent to " + order.getCustomerEmail());
            return ok;
        } catch (Exception ex) {
            String sanitized = emailService.sanitizeError(ex);
            log.warn("Resend payment slip failed for order {}: {}", order.getOrderId(), sanitized);
            order.setSlipEmailStatus("FAILED");
            order.setSlipEmailError(sanitized);
            orderRepository.save(order);

            Map<String, Object> fail = new LinkedHashMap<>();
            fail.put("orderId", order.getOrderId());
            fail.put("slipEmailStatus", "FAILED");
            fail.put("slipEmailError", sanitized);
            fail.put("error", sanitized);
            return fail;
        }
    }

    @Transactional
    public Map<String, Object> cancelOrderForUser(String username, String orderId) {
        Order order = findConfirmedOrderForUser(username, orderId);
        String current = order.getFulfillmentStatus() != null ? order.getFulfillmentStatus().trim() : "Placed";

        if ("Cancelled".equalsIgnoreCase(current)) {
            throw new IllegalArgumentException("Order is already cancelled.");
        }
        if ("Shipped".equalsIgnoreCase(current) || "Delivered".equalsIgnoreCase(current)) {
            throw new IllegalArgumentException("Orders already " + current + " cannot be cancelled. Please click Need Help? to request support.");
        }

        if (order.getOrderItems() != null) {
            for (OrderItem item : order.getOrderItems()) {
                Product product = item.getProduct();
                if (product != null && item.getQuantity() != null && item.getQuantity() > 0) {
                    productSizeService.restoreStockForCancellation(product, item.getSize(), item.getQuantity());
                }
            }
        }

        order.setFulfillmentStatus("Cancelled");
        orderRepository.save(order);

        log.info("Customer {} cancelled order {}", username, orderId);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("orderId", order.getOrderId());
        res.put("fulfillmentStatus", "Cancelled");
        res.put("message", "Order #" + order.getOrderId() + " cancelled successfully.");
        return res;
    }

    private Order findConfirmedOrderForUser(String username, String orderId) {
        User user = authService.getUserByUsername(username);
        Order order = orderRepository.findByOrderIdAndUser_UserId(orderId, user.getUserId())
                .orElseThrow(() -> new IllegalArgumentException("Order not found: " + orderId));
        if (order.getStatus() != OrderStatus.SUCCESS) {
            throw new IllegalArgumentException("Payment slip is available only for confirmed orders");
        }
        return order;
    }
}
