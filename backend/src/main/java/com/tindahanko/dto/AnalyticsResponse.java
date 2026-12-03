package com.tindahanko.dto;

import java.math.BigDecimal;
import java.util.List;

public class AnalyticsResponse {

    private BigDecimal todaySalesRevenue;
    private BigDecimal todayCashSales;
    private BigDecimal todayCreditSales;
    private BigDecimal totalSalesRevenue;
    private BigDecimal totalOutstandingReceivables;
    private BigDecimal totalCreditIssued;
    private BigDecimal totalRepaymentsCollected;
    private double collectionRate;
    private BigDecimal inventoryCostValuation;
    private BigDecimal inventoryRetailValuation;
    private long totalProducts;
    private long lowStockCount;
    private long outOfStockCount;
    private long totalCustomers;
    private long activeDebtorsCount;
    private long overdueDebtorsCount;
    private List<DailySalesPoint> dailySalesTrend;
    private List<TopProductItem> topSellingProducts;
    private List<CustomerResponse> topUnpaidCustomers;

    public static class DailySalesPoint {
        private String date;
        private String label;
        private BigDecimal cashSales;
        private BigDecimal creditSales;
        private BigDecimal totalSales;
        private long transactionCount;

        public DailySalesPoint(String date, String label, BigDecimal cashSales, BigDecimal creditSales, BigDecimal totalSales, long transactionCount) {
            this.date = date;
            this.label = label;
            this.cashSales = cashSales;
            this.creditSales = creditSales;
            this.totalSales = totalSales;
            this.transactionCount = transactionCount;
        }

        public String getDate() { return date; }
        public String getLabel() { return label; }
        public BigDecimal getCashSales() { return cashSales; }
        public BigDecimal getCreditSales() { return creditSales; }
        public BigDecimal getTotalSales() { return totalSales; }
        public long getTransactionCount() { return transactionCount; }
    }

    public static class TopProductItem {
        private Long productId;
        private String productName;
        private String category;
        private long totalUnitsSold;
        private BigDecimal totalRevenue;

        public TopProductItem(Long productId, String productName, String category, long totalUnitsSold, BigDecimal totalRevenue) {
            this.productId = productId;
            this.productName = productName;
            this.category = category;
            this.totalUnitsSold = totalUnitsSold;
            this.totalRevenue = totalRevenue;
        }

        public Long getProductId() { return productId; }
        public String getProductName() { return productName; }
        public String getCategory() { return category; }
        public long getTotalUnitsSold() { return totalUnitsSold; }
        public BigDecimal getTotalRevenue() { return totalRevenue; }
    }

    public BigDecimal getTodaySalesRevenue() { return todaySalesRevenue; }
    public void setTodaySalesRevenue(BigDecimal todaySalesRevenue) { this.todaySalesRevenue = todaySalesRevenue; }

    public BigDecimal getTodayCashSales() { return todayCashSales; }
    public void setTodayCashSales(BigDecimal todayCashSales) { this.todayCashSales = todayCashSales; }

    public BigDecimal getTodayCreditSales() { return todayCreditSales; }
    public void setTodayCreditSales(BigDecimal todayCreditSales) { this.todayCreditSales = todayCreditSales; }

    public BigDecimal getTotalSalesRevenue() { return totalSalesRevenue; }
    public void setTotalSalesRevenue(BigDecimal totalSalesRevenue) { this.totalSalesRevenue = totalSalesRevenue; }

    public BigDecimal getTotalOutstandingReceivables() { return totalOutstandingReceivables; }
    public void setTotalOutstandingReceivables(BigDecimal totalOutstandingReceivables) { this.totalOutstandingReceivables = totalOutstandingReceivables; }

    public BigDecimal getTotalCreditIssued() { return totalCreditIssued; }
    public void setTotalCreditIssued(BigDecimal totalCreditIssued) { this.totalCreditIssued = totalCreditIssued; }

    public BigDecimal getTotalRepaymentsCollected() { return totalRepaymentsCollected; }
    public void setTotalRepaymentsCollected(BigDecimal totalRepaymentsCollected) { this.totalRepaymentsCollected = totalRepaymentsCollected; }

    public double getCollectionRate() { return collectionRate; }
    public void setCollectionRate(double collectionRate) { this.collectionRate = collectionRate; }

    public BigDecimal getInventoryCostValuation() { return inventoryCostValuation; }
    public void setInventoryCostValuation(BigDecimal inventoryCostValuation) { this.inventoryCostValuation = inventoryCostValuation; }

    public BigDecimal getInventoryRetailValuation() { return inventoryRetailValuation; }
    public void setInventoryRetailValuation(BigDecimal inventoryRetailValuation) { this.inventoryRetailValuation = inventoryRetailValuation; }

    public long getTotalProducts() { return totalProducts; }
    public void setTotalProducts(long totalProducts) { this.totalProducts = totalProducts; }

    public long getLowStockCount() { return lowStockCount; }
    public void setLowStockCount(long lowStockCount) { this.lowStockCount = lowStockCount; }

    public long getOutOfStockCount() { return outOfStockCount; }
    public void setOutOfStockCount(long outOfStockCount) { this.outOfStockCount = outOfStockCount; }

    public long getTotalCustomers() { return totalCustomers; }
    public void setTotalCustomers(long totalCustomers) { this.totalCustomers = totalCustomers; }

    public long getActiveDebtorsCount() { return activeDebtorsCount; }
    public void setActiveDebtorsCount(long activeDebtorsCount) { this.activeDebtorsCount = activeDebtorsCount; }

    public long getOverdueDebtorsCount() { return overdueDebtorsCount; }
    public void setOverdueDebtorsCount(long overdueDebtorsCount) { this.overdueDebtorsCount = overdueDebtorsCount; }

    public List<DailySalesPoint> getDailySalesTrend() { return dailySalesTrend; }
    public void setDailySalesTrend(List<DailySalesPoint> dailySalesTrend) { this.dailySalesTrend = dailySalesTrend; }

    public List<TopProductItem> getTopSellingProducts() { return topSellingProducts; }
    public void setTopSellingProducts(List<TopProductItem> topSellingProducts) { this.topSellingProducts = topSellingProducts; }

    public List<CustomerResponse> getTopUnpaidCustomers() { return topUnpaidCustomers; }
    public void setTopUnpaidCustomers(List<CustomerResponse> topUnpaidCustomers) { this.topUnpaidCustomers = topUnpaidCustomers; }
}
