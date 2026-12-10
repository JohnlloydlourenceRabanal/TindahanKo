package com.tindahanko.service;

import com.tindahanko.dto.SmsLogResponse;
import com.tindahanko.entity.*;
import com.tindahanko.repository.CustomerRepository;
import com.tindahanko.repository.ProductRepository;
import com.tindahanko.repository.SmsLogRepository;
import com.tindahanko.repository.UserRepository;
import com.tindahanko.util.PaginationUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class SmsNotificationService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("MMM dd, yyyy");

    private final SemaphoreService semaphoreService;
    private final EmailService emailService;
    private final SmsLogRepository smsLogRepository;
    private final UserRepository userRepository;
    private final CustomerRepository customerRepository;
    private final ProductRepository productRepository;

    @Value("${cors.allowed-origins:http://localhost:5173}")
    private String allowedOrigins;

    public SmsNotificationService(SemaphoreService semaphoreService,
                                  EmailService emailService,
                                  SmsLogRepository smsLogRepository,
                                  UserRepository userRepository,
                                  CustomerRepository customerRepository,
                                  ProductRepository productRepository) {
        this.semaphoreService = semaphoreService;
        this.emailService = emailService;
        this.smsLogRepository = smsLogRepository;
        this.userRepository = userRepository;
        this.customerRepository = customerRepository;
        this.productRepository = productRepository;
    }

    private String getPortalLink() {
        String base = allowedOrigins != null ? allowedOrigins.split(",")[0].trim() : "http://localhost:5173";
        return base + "/portal";
    }

    /**
     * FR-021: Automated SMS alert to Store Customer after a new utang purchase.
     * Template from SRS Appendix B.
     */
    @Transactional
    public SmsLog sendUtangPurchaseAlert(Customer customer, BigDecimal purchaseAmount) {
        String dueText = customer.getDueDate() != null ? customer.getDueDate().format(DATE_FMT) : "TBA";
        String body = String.format(
                "[TindahanKo] Hi %s, a credit purchase of PHP %.2f was recorded on %s. Your total utang balance is PHP %.2f (Due: %s).",
                customer.getFullName(),
                purchaseAmount,
                LocalDate.now().format(DATE_FMT),
                customer.getCurrentBalance(),
                dueText
        );
        return dispatchAndLog(customer, null, customer.getMobileNumber(), SmsMessageType.UTANG_PURCHASE, body);
    }

    /**
     * FR-022: Manual or automated due date payment reminder to Store Customer.
     * Template from SRS Appendix B.
     */
    @Transactional
    public SmsLog sendDueDateReminder(Customer customer) {
        if (customer.getCurrentBalance().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(customer.getFullName() + " currently has no unpaid utang balance.");
        }
        String dueText = customer.getDueDate() != null ? customer.getDueDate().format(DATE_FMT) : "as soon as possible";
        String body = String.format(
                "[TindahanKo] Friendly reminder: Hi %s, your utang balance of PHP %.2f is due on %s. Check items at %s.",
                customer.getFullName(),
                customer.getCurrentBalance(),
                dueText,
                getPortalLink()
        );
        return dispatchAndLog(customer, null, customer.getMobileNumber(), SmsMessageType.DUE_REMINDER, body);
    }

    /**
     * FR-023: Automated low stock SMS alert to Store Owner when product stock <= reorder threshold.
     * Template from SRS Appendix B.
     */
    @Transactional
    public SmsLog sendLowStockAlert(Product product) {
        List<User> owners = userRepository.findByRole(Role.STORE_OWNER);
        String ownerMobile = owners.isEmpty() ? "09170000000" : owners.get(0).getMobileNumber();
        String body = String.format(
                "[TindahanKo Alert] Low stock warning: %s has %d units left (Reorder threshold: %d).",
                product.getProductName(),
                product.getStockQty(),
                product.getReorderThreshold()
        );
        return dispatchAndLog(null, product, ownerMobile, SmsMessageType.LOW_STOCK, body);
    }

    /**
     * FR-024: SMS confirmation receipt to Store Customer after a payment is completed.
     * Template from SRS Appendix B.
     */
    @Transactional
    public SmsLog sendPaymentReceipt(Customer customer, BigDecimal amountPaid, PaymentMethod method) {
        String body = String.format(
                "[TindahanKo] Thank you %s! We received your payment of PHP %.2f via %s. Your updated utang balance is PHP %.2f.",
                customer.getFullName(),
                amountPaid,
                method.name(),
                customer.getCurrentBalance()
        );
        return dispatchAndLog(customer, null, customer.getMobileNumber(), SmsMessageType.PAYMENT_RECEIPT, body);
    }

    /**
     * FR-022 Bulk trigger: Send reminders to all customers with active balances that are overdue or due within 3 days.
     */
    @Transactional
    public Map<String, Object> sendRemindersToDueAndOverdueCustomers() {
        LocalDate horizon = LocalDate.now().plusDays(3);
        List<Customer> debtors = customerRepository.findByCurrentBalanceGreaterThanOrderByCurrentBalanceDesc(BigDecimal.ZERO);
        List<SmsLogResponse> dispatched = new ArrayList<>();

        for (Customer c : debtors) {
            if (c.getDueDate() == null || !c.getDueDate().isAfter(horizon)) {
                SmsLog log = sendDueDateReminder(c);
                dispatched.add(SmsLogResponse.fromEntity(log));
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("remindersSent", dispatched.size());
        result.put("logs", dispatched);
        result.put("message", dispatched.isEmpty()
                ? "No customers have upcoming or overdue utang balances within the next 3 days."
                : "Dispatched " + dispatched.size() + " payment reminder(s).");
        return result;
    }

    /**
     * FR-023 On-demand check: Dispatch low stock alerts for all active low-stock products.
     */
    @Transactional
    public Map<String, Object> sendLowStockAlertsForAllLowItems() {
        List<Product> lowStock = productRepository.findLowStockActiveProducts();
        List<SmsLogResponse> dispatched = new ArrayList<>();
        for (Product p : lowStock) {
            SmsLog log = sendLowStockAlert(p);
            dispatched.add(SmsLogResponse.fromEntity(log));
        }

        Map<String, Object> result = new HashMap<>();
        result.put("alertsSent", dispatched.size());
        result.put("logs", dispatched);
        result.put("message", dispatched.isEmpty()
                ? "All products are currently above their reorder thresholds."
                : "Dispatched " + dispatched.size() + " low stock alert(s) to Store Owner.");
        return result;
    }

    /**
     * FR-025: Retrieve outgoing SMS logs with optional message type and delivery status filters.
     */
    @Transactional(readOnly = true)
    public Map<String, Object> getSmsLogs(String typeFilter, String statusFilter) {
        return getSmsLogs(typeFilter, statusFilter, 0, 50);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getSmsLogs(String typeFilter, String statusFilter, int page, int size) {
        List<SmsLog> allLogs = smsLogRepository.findAllByOrderBySentAtDescSmsIdDesc();

        List<SmsLogResponse> filtered = allLogs.stream()
                .filter(l -> typeFilter == null || typeFilter.isBlank() || "ALL".equalsIgnoreCase(typeFilter)
                        || l.getMessageType().name().equalsIgnoreCase(typeFilter))
                .filter(l -> statusFilter == null || statusFilter.isBlank() || "ALL".equalsIgnoreCase(statusFilter)
                        || l.getDeliveryStatus().name().equalsIgnoreCase(statusFilter))
                .map(SmsLogResponse::fromEntity)
                .toList();

        long sentCount = allLogs.stream().filter(l -> l.getDeliveryStatus() == SmsDeliveryStatus.SENT).count();
        long simulatedCount = allLogs.stream().filter(l -> l.getDeliveryStatus() == SmsDeliveryStatus.SIMULATED).count();
        long failedCount = allLogs.stream().filter(l -> l.getDeliveryStatus() == SmsDeliveryStatus.FAILED).count();

        Map<String, Object> res = new HashMap<>();
        List<SmsLogResponse> pagedLogs = PaginationUtils.paginate(filtered, page, size, res);
        res.put("logs", pagedLogs);
        res.put("semaphoreLiveConfigured", semaphoreService.isLiveConfigured());
        res.put("emailLiveConfigured", emailService.isLiveConfigured());
        res.put("gatewayModeDescription", semaphoreService.isLiveConfigured()
                ? "Live Semaphore SMS API v4 Enabled (with resilient automatic fallback)"
                : "Resilient Local Audit Fallback Active (all SMS notifications safely persisted to sms_logs)");
        res.put("summary", Map.of(
                "total", allLogs.size(),
                "sent", sentCount,
                "simulated", simulatedCount,
                "failed", failedCount
        ));
        return res;
    }

    private SmsLog dispatchAndLog(Customer customer, Product product, String recipientMobile,
                                  SmsMessageType messageType, String body) {
        SemaphoreService.SmsDispatchResult dispatchResult = semaphoreService.dispatchSms(recipientMobile, body);
        SmsDeliveryStatus status;
        try {
            status = SmsDeliveryStatus.valueOf(dispatchResult.status());
        } catch (IllegalArgumentException e) {
            status = SmsDeliveryStatus.FAILED;
        }
        SmsLog log = new SmsLog(
                customer,
                product,
                recipientMobile,
                messageType,
                body,
                status,
                dispatchResult.providerResponse()
        );
        return smsLogRepository.save(log);
    }
}
