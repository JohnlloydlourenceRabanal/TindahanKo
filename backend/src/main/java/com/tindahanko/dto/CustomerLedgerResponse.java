package com.tindahanko.dto;

import java.math.BigDecimal;
import java.util.List;

public class CustomerLedgerResponse {

    private CustomerResponse customer;
    private BigDecimal totalCharged;
    private BigDecimal totalPaid;
    private List<LedgerEntryResponse> ledgerEntries;
    private List<SaleTransactionResponse> creditPurchases;
    private List<PaymentResponse> payments;

    public CustomerLedgerResponse(CustomerResponse customer,
                                  BigDecimal totalCharged,
                                  BigDecimal totalPaid,
                                  List<LedgerEntryResponse> ledgerEntries,
                                  List<SaleTransactionResponse> creditPurchases,
                                  List<PaymentResponse> payments) {
        this.customer = customer;
        this.totalCharged = totalCharged;
        this.totalPaid = totalPaid;
        this.ledgerEntries = ledgerEntries;
        this.creditPurchases = creditPurchases;
        this.payments = payments;
    }

    public CustomerResponse getCustomer() { return customer; }
    public BigDecimal getTotalCharged() { return totalCharged; }
    public BigDecimal getTotalPaid() { return totalPaid; }
    public List<LedgerEntryResponse> getLedgerEntries() { return ledgerEntries; }
    public List<SaleTransactionResponse> getCreditPurchases() { return creditPurchases; }
    public List<PaymentResponse> getPayments() { return payments; }
}
