package com.tindahanko.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

public class CreateSaleRequest {

    @NotBlank(message = "Sale type is required (CASH or CREDIT)")
    private String saleType;

    private Long customerId;

    @NotEmpty(message = "At least one product item is required for a sale")
    @Valid
    private List<SaleItemRequest> items;

    @Size(max = 255, message = "Notes must not exceed 255 characters")
    private String notes;

    public String getSaleType() { return saleType; }
    public void setSaleType(String saleType) { this.saleType = saleType; }

    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }

    public List<SaleItemRequest> getItems() { return items; }
    public void setItems(List<SaleItemRequest> items) { this.items = items; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
