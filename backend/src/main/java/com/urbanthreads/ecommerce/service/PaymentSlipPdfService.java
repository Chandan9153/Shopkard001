package com.urbanthreads.ecommerce.service;

import com.urbanthreads.ecommerce.entity.Order;
import com.urbanthreads.ecommerce.entity.OrderItem;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Generates a clean, standards-compliant PDF 1.4 Payment Slip without external PDF library downloads.
 */
@Service
public class PaymentSlipPdfService {

    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy");

    public byte[] generateSlipPdf(Order order) {
        StringBuilder content = new StringBuilder();

        // Header Banner
        content.append("0.07 0.09 0.15 rg 40 735 515 58 re f\n");
        drawText(content, "F2", 18, 56, 766, "1 1 1", "SHOPKART");
        drawText(content, "F1", 10, 56, 749, "0.85 0.88 0.92", "Official Order & Payment Slip");
        drawText(content, "F2", 11, 395, 764, "1 1 1", "Order: " + safe(order.getOrderId()));

        String orderDateStr = order.getCreatedAt() != null
                ? order.getCreatedAt().format(DATE_TIME_FMT)
                : LocalDate.now().format(DATE_FMT);
        LocalDate estDate = order.getEstimatedDeliveryDate() != null
                ? order.getEstimatedDeliveryDate()
                : (order.getCreatedAt() != null ? order.getCreatedAt().toLocalDate().plusDays(4) : LocalDate.now().plusDays(4));
        String customerName = order.getUser() != null ? order.getUser().getUsername() : "Customer";
        String customerEmail = order.getCustomerEmail() != null && !order.getCustomerEmail().isBlank()
                ? order.getCustomerEmail()
                : (order.getUser() != null ? order.getUser().getEmail() : "-");
        boolean isCod = "COD".equalsIgnoreCase(order.getPaymentMethod());
        String paymentMethodLabel = isCod ? "Cash on Delivery (COD)" : "Online Payment (Razorpay)";
        String paymentStatusLabel = order.getPaymentStatus() != null && !order.getPaymentStatus().isBlank()
                ? order.getPaymentStatus()
                : (isCod ? "COD - Pay at Delivery" : "Paid");

        // Order Metadata Box
        int y = 708;
        drawText(content, "F2", 10, 45, y, "0.1 0.1 0.1", "Customer Name: ");
        drawText(content, "F1", 10, 140, y, "0.2 0.2 0.2", safe(customerName));
        drawText(content, "F2", 10, 320, y, "0.1 0.1 0.1", "Order Date: ");
        drawText(content, "F1", 10, 390, y, "0.2 0.2 0.2", orderDateStr);

        y -= 18;
        drawText(content, "F2", 10, 45, y, "0.1 0.1 0.1", "Customer Email: ");
        drawText(content, "F1", 10, 140, y, "0.2 0.2 0.2", safe(customerEmail));
        drawText(content, "F2", 10, 320, y, "0.1 0.1 0.1", "Est. Delivery: ");
        drawText(content, "F1", 10, 390, y, "0.2 0.2 0.2", estDate.format(DATE_FMT));

        y -= 18;
        drawText(content, "F2", 10, 45, y, "0.1 0.1 0.1", "Payment Method: ");
        drawText(content, "F1", 10, 140, y, "0.2 0.2 0.2", paymentMethodLabel);
        drawText(content, "F2", 10, 320, y, "0.1 0.1 0.1", "Payment Status: ");
        drawText(content, "F2", 10, 410, y, isCod ? "0.70 0.32 0.04" : "0.02 0.48 0.32", paymentStatusLabel);

        if (order.getShippingFullAddress() != null && !order.getShippingFullAddress().isBlank()) {
            y -= 18;
            String phonePart = (order.getShippingPhone() != null && !order.getShippingPhone().isBlank())
                    ? " (Mob: " + safe(order.getShippingPhone()) + ")"
                    : "";
            String line1 = safe(order.getShippingName()) + phonePart + " - " + safe(order.getShippingFullAddress());
            if (line1.length() > 75) {
                line1 = line1.substring(0, 72) + "...";
            }
            String line2 = (order.getShippingArea() != null && !order.getShippingArea().isBlank() ? order.getShippingArea() + ", " : "")
                    + safe(order.getShippingDistrict()) + ", " + safe(order.getShippingState())
                    + " - " + safe(order.getShippingPinCode()) + ", " + safe(order.getShippingCountry());
            if (line2.length() > 75) {
                line2 = line2.substring(0, 72) + "...";
            }
            drawText(content, "F2", 10, 45, y, "0.1 0.1 0.1", "Delivery Addr: ");
            drawText(content, "F1", 9, 130, y, "0.2 0.2 0.2", line1);
            y -= 14;
            drawText(content, "F1", 9, 130, y, "0.2 0.2 0.2", line2);
        }

        // Divider
        y -= 16;
        content.append("0.85 0.87 0.90 RG 1 w 40 ").append(y).append(" m 555 ").append(y).append(" l S\n");

        // Table Header
        y -= 24;
        content.append("0.95 0.96 0.98 rg 40 ").append(y - 6).append(" 515 22 re f\n");
        drawText(content, "F2", 9.5, 48, y, "0.15 0.15 0.15", "Item");
        drawText(content, "F2", 9.5, 315, y, "0.15 0.15 0.15", "Size");
        drawText(content, "F2", 9.5, 365, y, "0.15 0.15 0.15", "Qty");
        drawText(content, "F2", 9.5, 415, y, "0.15 0.15 0.15", "Price");
        drawText(content, "F2", 9.5, 490, y, "0.15 0.15 0.15", "Total");

        y -= 22;
        List<OrderItem> items = order.getOrderItems() != null ? order.getOrderItems() : List.of();
        BigDecimal computedSubtotal = BigDecimal.ZERO;

        for (OrderItem item : items) {
            if (y < 140) break; // keep cleanly within page
            String name = item.getProduct() != null ? item.getProduct().getName() : "Apparel Item";
            if (name.length() > 42) name = name.substring(0, 39) + "...";
            String size = item.getSize() != null ? item.getSize() : "M";
            int qty = item.getQuantity() != null ? item.getQuantity() : 1;
            BigDecimal unit = item.getPricePerUnit() != null ? item.getPricePerUnit() : BigDecimal.ZERO;
            BigDecimal lineTotal = item.getTotalPrice() != null ? item.getTotalPrice() : unit.multiply(BigDecimal.valueOf(qty));
            computedSubtotal = computedSubtotal.add(lineTotal);

            drawText(content, "F1", 9.5, 48, y, "0.15 0.15 0.15", safe(name));
            drawText(content, "F1", 9.5, 315, y, "0.25 0.25 0.25", safe(size));
            drawText(content, "F1", 9.5, 368, y, "0.25 0.25 0.25", String.valueOf(qty));
            drawText(content, "F1", 9.5, 415, y, "0.25 0.25 0.25", "Rs. " + fmt(unit));
            drawText(content, "F2", 9.5, 490, y, "0.10 0.10 0.10", "Rs. " + fmt(lineTotal));

            y -= 8;
            content.append("0.92 0.93 0.95 RG 0.5 w 40 ").append(y).append(" m 555 ").append(y).append(" l S\n");
            y -= 16;
        }

        // Totals Summary Box
        BigDecimal subtotal = order.getSubtotalAmount() != null ? order.getSubtotalAmount() : computedSubtotal;
        BigDecimal discount = order.getDiscountAmount() != null ? order.getDiscountAmount() : BigDecimal.ZERO;
        BigDecimal shipping = order.getShippingAmount() != null
                ? order.getShippingAmount()
                : (subtotal.compareTo(new BigDecimal("1999.00")) < 0 && subtotal.compareTo(BigDecimal.ZERO) > 0
                    ? new BigDecimal("99.00")
                    : BigDecimal.ZERO);
        BigDecimal total = order.getTotalAmount() != null ? order.getTotalAmount() : subtotal.add(shipping).subtract(discount);

        y -= 10;
        drawText(content, "F1", 10, 355, y, "0.25 0.25 0.25", "Subtotal:");
        drawText(content, "F2", 10, 480, y, "0.15 0.15 0.15", "Rs. " + fmt(subtotal));

        y -= 18;
        String discountLabel = order.getCouponCode() != null && !order.getCouponCode().isBlank()
                ? "Discount (" + order.getCouponCode() + "):"
                : "Discount:";
        drawText(content, "F1", 10, 355, y, "0.25 0.25 0.25", discountLabel);
        drawText(content, "F2", 10, 480, y, "0.02 0.48 0.32", "-Rs. " + fmt(discount));

        y -= 18;
        drawText(content, "F1", 10, 355, y, "0.25 0.25 0.25", "Delivery Charge:");
        drawText(content, "F2", 10, 480, y, "0.15 0.15 0.15",
                shipping.compareTo(BigDecimal.ZERO) == 0 ? "FREE" : "Rs. " + fmt(shipping));

        y -= 10;
        content.append("0.75 0.78 0.82 RG 1 w 350 ").append(y).append(" m 555 ").append(y).append(" l S\n");

        y -= 18;
        drawText(content, "F2", 12, 355, y, "0.07 0.09 0.15", "Grand Total:");
        drawText(content, "F2", 12, 480, y, "0.07 0.09 0.15", "Rs. " + fmt(total));

        // Footer Note
        drawText(content, "F1", 8.5, 45, 58, "0.45 0.48 0.52",
                "Thank you for shopping with ShopKart. This is a computer-generated payment slip.");

        return assemblePdf(content.toString());
    }

    @SuppressWarnings("unchecked")
    public byte[] generateAdminOverviewPdf(java.util.Map<String, Object> overview, String generatedBy) {
        StringBuilder content = new StringBuilder();
        content.append("0.07 0.09 0.15 rg 40 735 515 58 re f\n");
        drawText(content, "F2", 18, 56, 766, "1 1 1", "SHOPKART ADMIN");
        drawText(content, "F1", 10, 56, 749, "0.85 0.88 0.92", "Store Inventory, Sales & Operations Report");
        drawText(content, "F1", 9.5, 370, 764, "1 1 1",
                "Date: " + LocalDate.now().format(DATE_FMT));

        int y = 708;
        drawText(content, "F2", 10, 45, y, "0.1 0.1 0.1", "Generated By: ");
        drawText(content, "F1", 10, 130, y, "0.2 0.2 0.2", safe(generatedBy));

        y -= 22;
        drawText(content, "F2", 11, 45, y, "0.07 0.09 0.15", "Real-Time Store KPIs");
        y -= 18;
        drawText(content, "F1", 10, 45, y, "0.2 0.2 0.2",
                "Total Sales: Rs. " + overview.getOrDefault("totalSales", "0.00")
                        + "   |   Total Orders: " + overview.getOrDefault("totalOrders", 0)
                        + "   |   Customers: " + overview.getOrDefault("totalCustomers", 0));
        y -= 16;
        drawText(content, "F1", 10, 45, y, "0.2 0.2 0.2",
                "Avg Order Value: Rs. " + overview.getOrDefault("averageOrderValue", "0.00")
                        + "   |   Total SKUs: " + overview.getOrDefault("totalSkus", 0)
                        + "   |   Total Stock: " + overview.getOrDefault("totalStock", 0));
        y -= 16;
        drawText(content, "F1", 10, 45, y, "0.2 0.2 0.2",
                "Low Stock Items: " + overview.getOrDefault("lowStockCount", 0)
                        + "   |   Out of Stock Items: " + overview.getOrDefault("outOfStockCount", 0));

        y -= 24;
        drawText(content, "F2", 11, 45, y, "0.07 0.09 0.15", "Category Stock Distribution");
        y -= 16;
        Object catObj = overview.get("categoryDistribution");
        if (catObj instanceof java.util.Map<?, ?> catMap) {
            for (var entry : catMap.entrySet()) {
                drawText(content, "F1", 9.5, 55, y, "0.2 0.2 0.2",
                        safe(String.valueOf(entry.getKey())) + ": " + entry.getValue() + " units");
                y -= 14;
            }
        }

        y -= 12;
        drawText(content, "F2", 11, 45, y, "0.07 0.09 0.15", "Top Products Ranked by Sales");
        y -= 16;
        Object topObj = overview.get("rankedProducts");
        if (topObj instanceof List<?> list) {
            int shown = 0;
            for (Object itemObj : list) {
                if (shown >= 12 || y < 90) break;
                if (itemObj instanceof java.util.Map<?, ?> row) {
                    String name = String.valueOf(row.get("name"));
                    if (name.length() > 38) name = name.substring(0, 35) + "...";
                    drawText(content, "F1", 9, 55, y, "0.2 0.2 0.2",
                            (shown + 1) + ". " + safe(name) + " | Sold: " + row.get("totalSales")
                                    + " | Stock: " + row.get("stock") + " | Rs. " + row.get("price"));
                    y -= 14;
                    shown++;
                }
            }
        }

        drawText(content, "F1", 8.5, 45, 58, "0.45 0.48 0.52",
                "ShopKart Admin Dashboard - Live Database Report Export");
        return assemblePdf(content.toString());
    }

    private void drawText(StringBuilder sb, String font, double size, int x, int y, String rgb, String text) {
        sb.append("BT /").append(font).append(" ").append(size).append(" Tf ")
                .append(rgb).append(" rg ")
                .append(x).append(" ").append(y).append(" Td (")
                .append(pdfEscape(text))
                .append(") Tj ET\n");
    }

    private String pdfEscape(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("(", "\\(")
                .replace(")", "\\)")
                .replaceAll("[^\\x20-\\x7E]", " ");
    }

    private String safe(String s) {
        return s == null ? "" : s;
    }

    private String fmt(BigDecimal val) {
        return val.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private byte[] assemblePdf(String streamContent) {
        byte[] streamBytes = streamContent.getBytes(StandardCharsets.US_ASCII);
        List<Integer> offsets = new ArrayList<>();
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        writeAscii(out, "%PDF-1.4\n");

        offsets.add(out.size());
        writeAscii(out, "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n");

        offsets.add(out.size());
        writeAscii(out, "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n");

        offsets.add(out.size());
        writeAscii(out, "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R /F2 5 0 R >> >> /Contents 6 0 R >>\nendobj\n");

        offsets.add(out.size());
        writeAscii(out, "4 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n");

        offsets.add(out.size());
        writeAscii(out, "5 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold >>\nendobj\n");

        offsets.add(out.size());
        writeAscii(out, "6 0 obj\n<< /Length " + streamBytes.length + " >>\nstream\n");
        out.writeBytes(streamBytes);
        writeAscii(out, "\nendstream\nendobj\n");

        int xrefPos = out.size();
        writeAscii(out, "xref\n0 7\n");
        writeAscii(out, "0000000000 65535 f \n");
        for (int off : offsets) {
            writeAscii(out, String.format("%010d 00000 n \n", off));
        }
        writeAscii(out, "trailer\n<< /Size 7 /Root 1 0 R >>\nstartxref\n" + xrefPos + "\n%%EOF\n");
        return out.toByteArray();
    }

    private void writeAscii(ByteArrayOutputStream out, String text) {
        out.writeBytes(text.getBytes(StandardCharsets.US_ASCII));
    }
}
