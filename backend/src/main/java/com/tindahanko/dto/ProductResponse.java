package com.tindahanko.dto;

import com.tindahanko.entity.Product;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class ProductResponse {

    private Long productId;
    private String productName;
    private String category;
    private BigDecimal unitPrice;
    private BigDecimal costPrice;
    private Integer stockQty;
    private Integer reorderThreshold;
    private boolean lowStock;
    private String stockStatus;
    private BigDecimal inventoryCostValue;
    private BigDecimal inventoryRetailValue;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static ProductResponse fromEntity(Product product) {
        ProductResponse r = new ProductResponse();
        r.productId = product.getProductId();
        r.productName = product.getProductName();
        r.category = product.getCategory();
        r.unitPrice = product.getUnitPrice();
        r.costPrice = product.getCostPrice();
        r.stockQty = product.getStockQty();
        r.reorderThreshold = product.getReorderThreshold();
        r.lowStock = product.isLowStock();
        r.stockStatus = product.getStockStatus();
        BigDecimal qty = BigDecimal.valueOf(product.getStockQty());
        r.inventoryCostValue = product.getCostPrice().multiply(qty);
        r.inventoryRetailValue = product.getUnitPrice().multiply(qty);
        r.createdAt = product.getCreatedAt();
        r.updatedAt = product.getUpdatedAt();
        return r;
    }

    public Long getProductId() { return productId; }
    public String getProductName() { return productName; }
    public String getCategory() { return category; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public BigDecimal getCostPrice() { return costPrice; }
    public Integer getStockQty() { return stockQty; }
    public Integer getReorderThreshold() { return reorderThreshold; }
    public boolean isLowStock() { return lowStock; }
    public String getStockStatus() { return stockStatus; }
    public BigDecimal getInventoryCostValue() { return inventoryCostValue; }
    public BigDecimal getInventoryRetailValue() { return inventoryRetailValue; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
