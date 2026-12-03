package com.tindahanko.dto;

import com.tindahanko.entity.Customer;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class CustomerResponse {

    private Long customerId;
    private String fullName;
    private String mobileNumber;
    private String addressNote;
    private BigDecimal creditLimit;
    private BigDecimal currentBalance;
    private BigDecimal availableCredit;
    private LocalDate dueDate;
    private boolean overdue;
    private String paymentStatus;
    private double utilizationPercent;
    private LocalDateTime createdAt;

    public static CustomerResponse fromEntity(Customer customer, boolean hasPaidPayments) {
        CustomerResponse r = new CustomerResponse();
        r.customerId = customer.getCustomerId();
        r.fullName = customer.getFullName();
        r.mobileNumber = customer.getMobileNumber();
        r.addressNote = customer.getAddressNote();
        r.creditLimit = customer.getCreditLimit();
        r.currentBalance = customer.getCurrentBalance();
        r.availableCredit = customer.getAvailableCredit();
        r.dueDate = customer.getDueDate();
        r.overdue = customer.isOverdue();
        r.createdAt = customer.getCreatedAt();

        if (customer.getCurrentBalance().compareTo(BigDecimal.ZERO) == 0) {
            r.paymentStatus = "Paid";
        } else if (hasPaidPayments) {
            r.paymentStatus = "Partially Paid";
        } else {
            r.paymentStatus = "Unpaid";
        }

        if (customer.getCreditLimit().compareTo(BigDecimal.ZERO) > 0) {
            r.utilizationPercent = customer.getCurrentBalance()
                    .multiply(BigDecimal.valueOf(100))
                    .divide(customer.getCreditLimit(), 1, RoundingMode.HALF_UP)
                    .doubleValue();
        } else {
            r.utilizationPercent = 0.0;
        }
        return r;
    }

    public Long getCustomerId() { return customerId; }
    public String getFullName() { return fullName; }
    public String getMobileNumber() { return mobileNumber; }
    public String getAddressNote() { return addressNote; }
    public BigDecimal getCreditLimit() { return creditLimit; }
    public BigDecimal getCurrentBalance() { return currentBalance; }
    public BigDecimal getAvailableCredit() { return availableCredit; }
    public LocalDate getDueDate() { return dueDate; }
    public boolean isOverdue() { return overdue; }
    public String getPaymentStatus() { return paymentStatus; }
    public double getUtilizationPercent() { return utilizationPercent; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
