package com.tindahanko.dto;

import com.tindahanko.entity.Payment;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class PaymentResponse {

    private Long paymentId;
    private Long customerId;
    private String customerName;
    private String paymentMethod;
    private BigDecimal amountPaid;
    private String paymentStatus;
    private String paymongoRefId;
    private String notes;
    private BigDecimal updatedBalance;
    private LocalDateTime paidAt;
    private String smsStatus;

    public static PaymentResponse fromEntity(Payment payment, BigDecimal updatedBalance, String smsStatus) {
        PaymentResponse r = new PaymentResponse();
        r.paymentId = payment.getPaymentId();
        r.customerId = payment.getCustomer().getCustomerId();
        r.customerName = payment.getCustomer().getFullName();
        r.paymentMethod = payment.getPaymentMethod().name();
        r.amountPaid = payment.getAmountPaid();
        r.paymentStatus = payment.getPaymentStatus().name();
        r.paymongoRefId = payment.getPaymongoRefId();
        r.notes = payment.getNotes();
        r.updatedBalance = updatedBalance;
        r.paidAt = payment.getPaidAt();
        r.smsStatus = smsStatus;
        return r;
    }

    public Long getPaymentId() { return paymentId; }
    public Long getCustomerId() { return customerId; }
    public String getCustomerName() { return customerName; }
    public String getPaymentMethod() { return paymentMethod; }
    public BigDecimal getAmountPaid() { return amountPaid; }
    public String getPaymentStatus() { return paymentStatus; }
    public String getPaymongoRefId() { return paymongoRefId; }
    public String getNotes() { return notes; }
    public BigDecimal getUpdatedBalance() { return updatedBalance; }
    public LocalDateTime getPaidAt() { return paidAt; }
    public String getSmsStatus() { return smsStatus; }
}
