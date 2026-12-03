package com.tindahanko.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "product_id")
    private Long productId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @Column(name = "product_name", nullable = false, length = 100)
    private String productName;

    @Column(name = "category", nullable = false, length = 50)
    private String category;

    @Column(name = "unit_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "cost_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal costPrice;

    @Column(name = "stock_qty", nullable = false)
    private Integer stockQty;

    @Column(name = "reorder_threshold", nullable = false)
    private Integer reorderThreshold;

    @Column(name = "active", nullable = false)
    private Boolean active = true;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at")
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Product() {}

    public Product(User createdBy, String productName, String category, BigDecimal unitPrice,
                   BigDecimal costPrice, Integer stockQty, Integer reorderThreshold) {
        this.createdBy = createdBy;
        this.productName = productName;
        this.category = category;
        this.unitPrice = unitPrice;
        this.costPrice = costPrice;
        this.stockQty = stockQty;
        this.reorderThreshold = reorderThreshold;
        this.active = true;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public boolean isLowStock() {
        return stockQty != null && reorderThreshold != null && stockQty <= reorderThreshold;
    }

    public String getStockStatus() {
        if (stockQty == null || stockQty <= 0) {
            return "OUT_OF_STOCK";
        }
        if (reorderThreshold != null && stockQty <= reorderThreshold) {
            return "LOW_STOCK";
        }
        return "IN_STOCK";
    }

    public void adjustStock(int delta) {
        int updated = (this.stockQty == null ? 0 : this.stockQty) + delta;
        if (updated < 0) {
            throw new IllegalArgumentException("Insufficient stock for '" + productName + "'. Available: " + this.stockQty);
        }
        this.stockQty = updated;
        this.updatedAt = LocalDateTime.now();
    }

    public void deductStockOnSale(int qty) {
        if (qty <= 0) {
            throw new IllegalArgumentException("Sale quantity must be at least 1.");
        }
        adjustStock(-qty);
    }

    public Long getProductId() {
        return productId;
    }

    public void setProductId(Long productId) {
        this.productId = productId;
    }

    public User getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(User createdBy) {
        this.createdBy = createdBy;
    }

    public String getProductName() {
        return productName;
    }

    public void setProductName(String productName) {
        this.productName = productName;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
    }

    public BigDecimal getCostPrice() {
        return costPrice;
    }

    public void setCostPrice(BigDecimal costPrice) {
        this.costPrice = costPrice;
    }

    public Integer getStockQty() {
        return stockQty;
    }

    public void setStockQty(Integer stockQty) {
        this.stockQty = stockQty;
    }

    public Integer getReorderThreshold() {
        return reorderThreshold;
    }

    public void setReorderThreshold(Integer reorderThreshold) {
        this.reorderThreshold = reorderThreshold;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
