package com.urbanthreads.ecommerce.service;

import com.urbanthreads.ecommerce.entity.Order;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final EmailTransport emailTransport;

    public EmailService(EmailTransport emailTransport) {
        this.emailTransport = emailTransport;
    }

    public boolean isConfigured() {
        return emailTransport.isConfigured();
    }

    public boolean isLocalDevInbox() {
        return emailTransport instanceof DefaultEmailTransport det && det.isLocalDevInbox();
    }

    public void sendOtpEmail(String toEmail, String plainOtp) {
        if (!isConfigured()) {
            throw new IllegalStateException("Email service is not configured yet (setup pending)");
        }
        String subject = "ShopKart Checkout Verification Code";
        String html = "<div style=\"font-family:Arial,sans-serif;max-width:520px;margin:0 auto;padding:24px;border:1px solid #e5e7eb;border-radius:10px;\">"
                + "<h2 style=\"color:#111827;margin-top:0;\">ShopKart Order Verification</h2>"
                + "<p style=\"color:#374151;\">Use the 6-digit verification code below to confirm your checkout on ShopKart:</p>"
                + "<div style=\"font-size:28px;font-weight:bold;letter-spacing:6px;background:#f3f4f6;padding:14px 20px;border-radius:8px;text-align:center;color:#b45309;margin:18px 0;\">"
                + plainOtp
                + "</div>"
                + "<p style=\"color:#6b7280;font-size:13px;\">This OTP expires in <strong>5 minutes</strong>. Do not share this code with anyone.</p>"
                + "</div>";

        emailTransport.sendMail(toEmail, subject, html, null, null);
        log.info("Checkout verification OTP email dispatched to {}", maskEmail(toEmail));
    }

    public void sendPaymentSlipEmail(Order order, byte[] pdfBytes) {
        String recipient = order.getCustomerEmail();
        if (recipient == null || recipient.isBlank()) {
            throw new IllegalStateException("No verified customer email found for order " + order.getOrderId());
        }
        if (!isConfigured()) {
            throw new IllegalStateException("Email service is not configured yet (setup pending)");
        }

        String paymentStatus = order.getPaymentStatus() != null
                ? order.getPaymentStatus()
                : ("COD".equalsIgnoreCase(order.getPaymentMethod()) ? "COD - Pay at Delivery" : "Paid");
        String estDate = order.getEstimatedDeliveryDate() != null
                ? order.getEstimatedDeliveryDate().format(DateTimeFormatter.ofPattern("dd MMM yyyy"))
                : "Within 4-5 business days";

        String subject = "ShopKart Payment Slip - Order " + order.getOrderId();
        String discountLine = (order.getDiscountAmount() != null && order.getDiscountAmount().compareTo(BigDecimal.ZERO) > 0)
                ? "<p style=\"margin:4px 0;color:#059669;\">Discount (" + escape(order.getCouponCode()) + "): -Rs. " + order.getDiscountAmount() + "</p>"
                : "";

        String html = "<div style=\"font-family:Arial,sans-serif;max-width:580px;margin:0 auto;padding:24px;border:1px solid #e5e7eb;border-radius:10px;\">"
                + "<h2 style=\"color:#111827;margin-top:0;\">Thank you for shopping with ShopKart!</h2>"
                + "<p style=\"color:#374151;\">Hi <strong>" + escape(order.getUser().getUsername()) + "</strong>, your order <strong>" + escape(order.getOrderId()) + "</strong> is confirmed.</p>"
                + "<div style=\"background:#f9fafb;padding:14px;border-radius:8px;margin:14px 0;font-size:14px;\">"
                + "<p style=\"margin:4px 0;\"><strong>Payment Method:</strong> " + ("COD".equalsIgnoreCase(order.getPaymentMethod()) ? "Cash on Delivery" : "Razorpay Online") + "</p>"
                + "<p style=\"margin:4px 0;\"><strong>Payment Status:</strong> " + escape(paymentStatus) + "</p>"
                + discountLine
                + "<p style=\"margin:4px 0;\"><strong>Total Amount:</strong> Rs. " + order.getTotalAmount() + "</p>"
                + "<p style=\"margin:4px 0;\"><strong>Estimated Delivery:</strong> " + estDate + "</p>"
                + "</div>"
                + "<p style=\"color:#6b7280;font-size:13px;\">Your official PDF payment slip is attached to this email.</p>"
                + "</div>";

        emailTransport.sendMail(recipient, subject, html, pdfBytes, "ShopKart-Slip-" + order.getOrderId() + ".pdf");
        log.info("Payment slip email sent for order {} to {}", order.getOrderId(), maskEmail(recipient));
    }

    public String sanitizeError(Throwable t) {
        if (t == null || t.getMessage() == null || t.getMessage().isBlank()) {
            return "Failed to send email";
        }
        String msg = t.getMessage().replaceAll("(?i)(password|pass|secret|api[_-]?key|token)=\\S+", "$1=***");
        return msg.length() > 350 ? msg.substring(0, 350) : msg;
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) return "***";
        int at = email.indexOf('@');
        if (at <= 1) return "***" + email.substring(at);
        return email.charAt(0) + "***" + email.substring(at);
    }

    private String escape(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
