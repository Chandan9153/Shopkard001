package com.urbanthreads.ecommerce.dto;

import java.math.BigDecimal;
import java.util.List;

public class BusinessReportResponse {
    private String period;
    private BigDecimal totalRevenue;
    private Long totalItemsSold;
    private List<CategoryBreakdown> categoryBreakdown;

    public static class CategoryBreakdown {
        private String categoryName;
        private Long itemsCount;
        private BigDecimal revenue;

        public CategoryBreakdown() {}

        public CategoryBreakdown(String categoryName, Long itemsCount, BigDecimal revenue) {
            this.categoryName = categoryName;
            this.itemsCount = itemsCount;
            this.revenue = revenue;
        }

        public String getCategoryName() { return categoryName; }
        public void setCategoryName(String categoryName) { this.categoryName = categoryName; }

        public Long getItemsCount() { return itemsCount; }
        public void setItemsCount(Long itemsCount) { this.itemsCount = itemsCount; }

        public BigDecimal getRevenue() { return revenue; }
        public void setRevenue(BigDecimal revenue) { this.revenue = revenue; }
    }

    public BusinessReportResponse() {}

    public BusinessReportResponse(String period, BigDecimal totalRevenue, Long totalItemsSold, List<CategoryBreakdown> categoryBreakdown) {
        this.period = period;
        this.totalRevenue = totalRevenue;
        this.totalItemsSold = totalItemsSold;
        this.categoryBreakdown = categoryBreakdown;
    }

    public String getPeriod() { return period; }
    public void setPeriod(String period) { this.period = period; }

    public BigDecimal getTotalRevenue() { return totalRevenue; }
    public void setTotalRevenue(BigDecimal totalRevenue) { this.totalRevenue = totalRevenue; }

    public Long getTotalItemsSold() { return totalItemsSold; }
    public void setTotalItemsSold(Long totalItemsSold) { this.totalItemsSold = totalItemsSold; }

    public List<CategoryBreakdown> getCategoryBreakdown() { return categoryBreakdown; }
    public void setCategoryBreakdown(List<CategoryBreakdown> categoryBreakdown) { this.categoryBreakdown = categoryBreakdown; }
}
