package com.tindahanko.dto;

import com.tindahanko.entity.SaleTransaction;
import com.tindahanko.entity.TransactionItem;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class SaleTransactionResponse {

    private Long transactionId;
    private String saleType;
    private String status;
    private BigDecimal totalAmount;
    private Long customerId;
    private String customerName;
    private String customerMobile;
    private BigDecimal customerUpdatedBalance;
    private String processedBy;
    private String notes;
    private LocalDateTime createdAt;
    private List<SaleItemDetail> items = new ArrayList<>();
    private List<String> alertsTriggered = new ArrayList<>();

    public static class SaleItemDetail {
        private Long itemId;
        private Long productId;
        private String productName;
        private Integer quantity;
        private BigDecimal unitPrice;
        private BigDecimal subtotal;

        public static SaleItemDetail fromEntity(TransactionItem item) {
            SaleItemDetail d = new SaleItemDetail();
            d.itemId = item.getItemId();
            d.productId = item.getProduct() != null ? item.getProduct().getProductId() : null;
            d.productName = item.getProductNameSnapshot();
            d.quantity = item.getQuantity();
            d.unitPrice = item.getUnitPrice();
            d.subtotal = item.getSubtotal();
            return d;
        }

        public Long getItemId() { return itemId; }
        public Long getProductId() { return productId; }
        public String getProductName() { return productName; }
        public Integer getQuantity() { return quantity; }
        public BigDecimal getUnitPrice() { return unitPrice; }
        public BigDecimal getSubtotal() { return subtotal; }
    }

    public static SaleTransactionResponse fromEntity(SaleTransaction tx) {
        SaleTransactionResponse r = new SaleTransactionResponse();
        r.transactionId = tx.getTransactionId();
        r.saleType = tx.getSaleType().name();
        r.status = tx.getStatus().name();
        r.totalAmount = tx.getTotalAmount();
        if (tx.getCustomer() != null) {
            r.customerId = tx.getCustomer().getCustomerId();
            r.customerName = tx.getCustomer().getFullName();
            r.customerMobile = tx.getCustomer().getMobileNumber();
            r.customerUpdatedBalance = tx.getCustomer().getCurrentBalance();
        }
        if (tx.getUser() != null) {
            r.processedBy = tx.getUser().getFullName();
        }
        r.notes = tx.getNotes();
        r.createdAt = tx.getCreatedAt();
        if (tx.getItems() != null) {
            r.items = tx.getItems().stream().map(SaleItemDetail::fromEntity).toList();
        }
        return r;
    }

    public Long getTransactionId() { return transactionId; }
    public String getSaleType() { return saleType; }
    public String getStatus() { return status; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public Long getCustomerId() { return customerId; }
    public String getCustomerName() { return customerName; }
    public String getCustomerMobile() { return customerMobile; }
    public BigDecimal getCustomerUpdatedBalance() { return customerUpdatedBalance; }
    public String getProcessedBy() { return processedBy; }
    public String getNotes() { return notes; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public List<SaleItemDetail> getItems() { return items; }
    public List<String> getAlertsTriggered() { return alertsTriggered; }
    public void setAlertsTriggered(List<String> alertsTriggered) { this.alertsTriggered = alertsTriggered; }
}
