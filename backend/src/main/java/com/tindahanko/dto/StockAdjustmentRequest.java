package com.tindahanko.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class StockAdjustmentRequest {

    @NotNull(message = "Quantity change (delta) is required")
    private Integer delta;

    @Size(max = 200, message = "Reason must not exceed 200 characters")
    private String reason;

    public Integer getDelta() { return delta; }
    public void setDelta(Integer delta) { this.delta = delta; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
