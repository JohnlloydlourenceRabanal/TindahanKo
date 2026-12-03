package com.tindahanko.dto;

import com.tindahanko.entity.CreditLedgerEntry;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class LedgerEntryResponse {

    private Long ledgerId;
    private String entryType;
    private BigDecimal amount;
    private BigDecimal runningBalance;
    private Long transactionId;
    private Long paymentId;
    private String description;
    private LocalDateTime createdAt;

    public static LedgerEntryResponse fromEntity(CreditLedgerEntry entry) {
        LedgerEntryResponse r = new LedgerEntryResponse();
        r.ledgerId = entry.getLedgerId();
        r.entryType = entry.getEntryType().name();
        r.amount = entry.getAmount();
        r.runningBalance = entry.getRunningBalance();
        r.transactionId = entry.getTransaction() != null ? entry.getTransaction().getTransactionId() : null;
        r.paymentId = entry.getPayment() != null ? entry.getPayment().getPaymentId() : null;
        r.description = entry.getDescription();
        r.createdAt = entry.getCreatedAt();
        return r;
    }

    public Long getLedgerId() { return ledgerId; }
    public String getEntryType() { return entryType; }
    public BigDecimal getAmount() { return amount; }
    public BigDecimal getRunningBalance() { return runningBalance; }
    public Long getTransactionId() { return transactionId; }
    public Long getPaymentId() { return paymentId; }
    public String getDescription() { return description; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
