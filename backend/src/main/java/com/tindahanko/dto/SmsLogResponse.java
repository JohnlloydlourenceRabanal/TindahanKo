package com.tindahanko.dto;

import com.tindahanko.entity.SmsLog;
import java.time.LocalDateTime;

public class SmsLogResponse {

    private Long smsId;
    private Long customerId;
    private String customerName;
    private Long productId;
    private String productName;
    private String recipientMobile;
    private String messageType;
    private String messageBody;
    private String deliveryStatus;
    private String providerResponse;
    private LocalDateTime sentAt;

    public static SmsLogResponse fromEntity(SmsLog log) {
        SmsLogResponse r = new SmsLogResponse();
        r.smsId = log.getSmsId();
        if (log.getCustomer() != null) {
            r.customerId = log.getCustomer().getCustomerId();
            r.customerName = log.getCustomer().getFullName();
        }
        if (log.getProduct() != null) {
            r.productId = log.getProduct().getProductId();
            r.productName = log.getProduct().getProductName();
        }
        r.recipientMobile = log.getRecipientMobile();
        r.messageType = log.getMessageType().name();
        r.messageBody = log.getMessageBody();
        r.deliveryStatus = log.getDeliveryStatus().name();
        r.providerResponse = log.getProviderResponse();
        r.sentAt = log.getSentAt();
        return r;
    }

    public Long getSmsId() { return smsId; }
    public Long getCustomerId() { return customerId; }
    public String getCustomerName() { return customerName; }
    public Long getProductId() { return productId; }
    public String getProductName() { return productName; }
    public String getRecipientMobile() { return recipientMobile; }
    public String getMessageType() { return messageType; }
    public String getMessageBody() { return messageBody; }
    public String getDeliveryStatus() { return deliveryStatus; }
    public String getProviderResponse() { return providerResponse; }
    public LocalDateTime getSentAt() { return sentAt; }
}
