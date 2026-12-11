package com.tindahanko.service;

import com.tindahanko.dto.*;
import com.tindahanko.entity.*;
import com.tindahanko.exception.ResourceConflictException;
import com.tindahanko.exception.ResourceNotFoundException;
import com.tindahanko.repository.*;
import com.tindahanko.util.PaginationUtils;
import com.tindahanko.util.PhoneUtils;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final SaleTransactionRepository saleTransactionRepository;
    private final PaymentRepository paymentRepository;
    private final CreditLedgerEntryRepository ledgerEntryRepository;
    private final SmsLogRepository smsLogRepository;
    private final UserRepository userRepository;
    private final SmsNotificationService smsNotificationService;

    public CustomerService(CustomerRepository customerRepository,
                           SaleTransactionRepository saleTransactionRepository,
                           PaymentRepository paymentRepository,
                           CreditLedgerEntryRepository ledgerEntryRepository,
                           SmsLogRepository smsLogRepository,
                           UserRepository userRepository,
                           SmsNotificationService smsNotificationService) {
        this.customerRepository = customerRepository;
        this.saleTransactionRepository = saleTransactionRepository;
        this.paymentRepository = paymentRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.smsLogRepository = smsLogRepository;
        this.userRepository = userRepository;
        this.smsNotificationService = smsNotificationService;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> listCustomers(String search, String filter) {
        return listCustomers(search, filter, 0, 50);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> listCustomers(String search, String filter, int page, int size) {
        List<Customer> all = customerRepository.findAllByOrderByFullNameAsc();
        String cleanSearch = search != null ? search.trim().toLowerCase() : "";
        String cleanFilter = filter != null ? filter.trim().toUpperCase() : "ALL";

        List<CustomerResponse> responses = all.stream()
                .filter(c -> cleanSearch.isEmpty()
                        || c.getFullName().toLowerCase().contains(cleanSearch)
                        || c.getMobileNumber().toLowerCase().contains(cleanSearch)
                        || (c.getAddressNote() != null && c.getAddressNote().toLowerCase().contains(cleanSearch)))
                .filter(c -> switch (cleanFilter) {
                    case "WITH_BALANCE" -> c.getCurrentBalance().compareTo(BigDecimal.ZERO) > 0;
                    case "OVERDUE" -> c.isOverdue();
                    case "PAID" -> c.getCurrentBalance().compareTo(BigDecimal.ZERO) == 0;
                    default -> true;
                })
                .map(c -> CustomerResponse.fromEntity(c, hasPaidPayments(c.getCustomerId())))
                .toList();

        BigDecimal totalReceivables = all.stream()
                .map(Customer::getCurrentBalance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        long activeDebtors = all.stream().filter(c -> c.getCurrentBalance().compareTo(BigDecimal.ZERO) > 0).count();
        long overdueCount = all.stream().filter(Customer::isOverdue).count();

        Map<String, Object> result = new HashMap<>();
        List<CustomerResponse> pagedCustomers = PaginationUtils.paginate(responses, page, size, result);
        result.put("customers", pagedCustomers);
        result.put("summary", Map.of(
                "totalCustomers", all.size(),
                "activeDebtorsCount", activeDebtors,
                "overdueCount", overdueCount,
                "totalReceivables", totalReceivables
        ));
        return result;
    }

    @Transactional(readOnly = true)
    public CustomerResponse getCustomerById(Long customerId) {
        Customer customer = findCustomer(customerId);
        return CustomerResponse.fromEntity(customer, hasPaidPayments(customerId));
    }

    @Transactional(readOnly = true)
    public Map<String, Object> lookupRegisteredUserByMobile(String rawMobile) {
        Map<String, Object> result = new HashMap<>();
        result.put("found", false);
        result.put("fullName", "");
        result.put("alreadyCustomer", false);

        if (rawMobile == null || rawMobile.isBlank()) {
            return result;
        }

        String trimmed = rawMobile.trim();
        String normalized;
        try {
            normalized = PhoneUtils.normalizePhilippineMobile(trimmed);
        } catch (IllegalArgumentException ex) {
            return result;
        }

        boolean alreadyCustomer = customerRepository.existsByMobileNumber(normalized);
        result.put("alreadyCustomer", alreadyCustomer);

        Optional<User> userOpt = userRepository.findByMobileNumber(normalized);
        if (userOpt.isEmpty() && !trimmed.equals(normalized)) {
            userOpt = userRepository.findByMobileNumber(trimmed);
        }

        if (userOpt.isPresent()) {
            User user = userOpt.get();
            result.put("found", true);
            result.put("fullName", user.getFullName());
            result.put("username", user.getUsername());
            return result;
        }

        Optional<Customer> existingCustomer = customerRepository.findByMobileNumber(normalized);
        if (existingCustomer.isPresent()) {
            result.put("found", true);
            result.put("fullName", existingCustomer.get().getFullName());
        }

        return result;
    }

    @Transactional
    public CustomerResponse createCustomer(CustomerRequest request) {
        String normalizedMobile = PhoneUtils.normalizePhilippineMobile(request.getMobileNumber());
        if (customerRepository.existsByMobileNumber(normalizedMobile)) {
            throw new ResourceConflictException("A customer with mobile number '" + normalizedMobile + "' is already registered.");
        }

        Customer customer = new Customer(
                request.getFullName().trim(),
                normalizedMobile,
                request.getAddressNote() != null ? request.getAddressNote().trim() : "",
                request.getCreditLimit(),
                request.getDueDate()
        );
        Customer saved = customerRepository.save(customer);
        return CustomerResponse.fromEntity(saved, false);
    }

    @Transactional
    public CustomerResponse updateCustomer(Long customerId, CustomerRequest request) {
        Customer customer = findCustomer(customerId);
        String normalizedMobile = PhoneUtils.normalizePhilippineMobile(request.getMobileNumber());

        if (customerRepository.existsByMobileNumberAndCustomerIdNot(normalizedMobile, customerId)) {
            throw new ResourceConflictException("Mobile number '" + normalizedMobile + "' is already assigned to another customer.");
        }

        customer.setFullName(request.getFullName().trim());
        customer.setMobileNumber(normalizedMobile);
        customer.setAddressNote(request.getAddressNote() != null ? request.getAddressNote().trim() : "");
        customer.setCreditLimit(request.getCreditLimit());
        customer.setDueDate(request.getDueDate());

        Customer saved = customerRepository.save(customer);
        return CustomerResponse.fromEntity(saved, hasPaidPayments(customerId));
    }

    @Transactional
    public Map<String, Object> deleteCustomer(Long customerId) {
        Customer customer = findCustomer(customerId);
        if (customer.getCurrentBalance().compareTo(BigDecimal.ZERO) > 0) {
            throw new ResourceConflictException(String.format(
                    "Cannot delete %s while there is an unpaid utang balance of PHP %.2f.",
                    customer.getFullName(), customer.getCurrentBalance()
            ));
        }
        if (saleTransactionRepository.existsByCustomerCustomerId(customerId)
                || paymentRepository.existsByCustomerCustomerId(customerId)
                || ledgerEntryRepository.existsByCustomerCustomerId(customerId)
                || smsLogRepository.existsByCustomerCustomerId(customerId)) {
            throw new ResourceConflictException("Cannot delete customer '" + customer.getFullName()
                    + "' because they have recorded sales, payments, or SMS history in the ledger.");
        }
        customerRepository.delete(customer);
        return Map.of("success", true, "message", "Customer profile '" + customer.getFullName() + "' deleted successfully.");
    }

    @Transactional(readOnly = true)
    public CustomerLedgerResponse getCustomerLedger(Long customerId) {
        Customer customer = findCustomer(customerId);
        return buildLedgerResponse(customer);
    }

    /**
     * FR-017, FR-018, FR-019, FR-020: Customer Balance Portal lookup by 11-digit Philippine mobile number.
     */
    @Transactional(readOnly = true)
    public CustomerLedgerResponse getCustomerPortalByMobile(String rawMobile) {
        String normalized = PhoneUtils.normalizePhilippineMobile(rawMobile);
        Customer customer = customerRepository.findByMobileNumber(normalized)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No utang ledger profile found for mobile number " + normalized + ". Please ask the Store Owner to register your profile."
                ));
        return buildLedgerResponse(customer);
    }

    /**
     * Authenticated customer portal lookup using the logged-in user's mobile number.
     * Returns Optional.empty() if the registered user doesn't have an owner-created ledger profile yet.
     */
    @Transactional(readOnly = true)
    public Optional<CustomerLedgerResponse> findCustomerPortalForUser(User user) {
        try {
            String normalized = PhoneUtils.normalizePhilippineMobile(user.getMobileNumber());
            return customerRepository.findByMobileNumber(normalized).map(this::buildLedgerResponse);
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    @Transactional(readOnly = true)
    public CustomerLedgerResponse getAuthenticatedCustomerPortalById(User user, Long customerId) {
        Customer targetCustomer = findCustomer(customerId);
        String userMobile = PhoneUtils.normalizePhilippineMobile(user.getMobileNumber());
        if (!targetCustomer.getMobileNumber().equals(userMobile)) {
            throw new AccessDeniedException("Access denied: You cannot access another customer's utang ledger record.");
        }
        return buildLedgerResponse(targetCustomer);
    }

    /**
     * FR-013, FR-014, FR-024: Record cash repayment against customer's utang balance.
     */
    @Transactional
    public PaymentResponse recordPayment(Long customerId, Long ownerUserId, PaymentRequest request) {
        Customer customer = findCustomer(customerId);
        User owner = userRepository.findById(ownerUserId)
                .orElseThrow(() -> new IllegalArgumentException("Store Owner account not found."));

        PaymentMethod method;
        try {
            method = request.getPaymentMethod() != null && !request.getPaymentMethod().isBlank()
                    ? PaymentMethod.valueOf(request.getPaymentMethod().trim().toUpperCase())
                    : PaymentMethod.CASH;
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid payment method. Supported methods: CASH, GCASH, MAYA.");
        }

        // Validate and deduct customer running balance
        customer.applyPayment(request.getAmountPaid());
        Customer updatedCustomer = customerRepository.save(customer);

        // Persist Payment record
        String noteText = request.getNotes() != null && !request.getNotes().isBlank()
                ? request.getNotes().trim()
                : "Cash repayment recorded at counter";
        Payment payment = new Payment(
                updatedCustomer,
                owner,
                method,
                request.getAmountPaid(),
                PaymentStatus.PAID,
                noteText
        );
        Payment savedPayment = paymentRepository.save(payment);

        // Append CreditLedgerEntry (PAYMENT)
        CreditLedgerEntry entry = new CreditLedgerEntry(
                updatedCustomer,
                null,
                savedPayment,
                LedgerEntryType.PAYMENT,
                request.getAmountPaid(),
                updatedCustomer.getCurrentBalance(),
                method.name() + " Repayment" + (request.getNotes() != null && !request.getNotes().isBlank()
                        ? " - " + request.getNotes().trim() : "")
        );
        ledgerEntryRepository.save(entry);

        // Reconcile status of open credit transactions
        reconcileCreditTransactions(updatedCustomer);

        // FR-024: Dispatch SMS confirmation receipt
        SmsLog smsLog = smsNotificationService.sendPaymentReceipt(updatedCustomer, request.getAmountPaid(), method);

        return PaymentResponse.fromEntity(savedPayment, updatedCustomer.getCurrentBalance(), smsLog.getDeliveryStatus().name());
    }

    /**
     * Customer self-service online repayment (GCash / Maya) scoped strictly to the logged-in customer's own mobile number.
     */
    @Transactional
    public PaymentResponse recordOnlineCustomerPayment(User user, PaymentRequest request) {
        String normalizedMobile = PhoneUtils.normalizePhilippineMobile(user.getMobileNumber());
        Customer customer = customerRepository.findByMobileNumber(normalizedMobile)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No utang ledger profile is linked to your mobile number (" + normalizedMobile + ")."
                ));

        PaymentMethod method;
        try {
            method = request.getPaymentMethod() != null && !request.getPaymentMethod().isBlank()
                    ? PaymentMethod.valueOf(request.getPaymentMethod().trim().toUpperCase())
                    : PaymentMethod.GCASH;
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid online payment method. Choose GCASH or MAYA.");
        }

        if (method != PaymentMethod.GCASH && method != PaymentMethod.MAYA) {
            throw new IllegalArgumentException("Online repayments only support GCASH or MAYA.");
        }

        customer.applyPayment(request.getAmountPaid());
        Customer updatedCustomer = customerRepository.save(customer);

        String refId = (request.getReferenceNumber() != null && !request.getReferenceNumber().isBlank())
                ? request.getReferenceNumber().trim()
                : method.name() + "-" + System.currentTimeMillis();

        String noteText = (request.getNotes() != null && !request.getNotes().isBlank())
                ? request.getNotes().trim() + " (Ref: " + refId + ")"
                : "Online " + method.name() + " repayment (Ref: " + refId + ")";

        Payment payment = new Payment(
                updatedCustomer,
                user,
                method,
                request.getAmountPaid(),
                PaymentStatus.PAID,
                noteText
        );
        payment.setPaymongoRefId(refId);
        Payment savedPayment = paymentRepository.save(payment);

        CreditLedgerEntry entry = new CreditLedgerEntry(
                updatedCustomer,
                null,
                savedPayment,
                LedgerEntryType.PAYMENT,
                request.getAmountPaid(),
                updatedCustomer.getCurrentBalance(),
                "Online " + method.name() + " Repayment (Ref: " + refId + ")"
        );
        ledgerEntryRepository.save(entry);

        reconcileCreditTransactions(updatedCustomer);

        SmsLog smsLog = smsNotificationService.sendPaymentReceipt(updatedCustomer, request.getAmountPaid(), method);

        return PaymentResponse.fromEntity(savedPayment, updatedCustomer.getCurrentBalance(), smsLog.getDeliveryStatus().name());
    }

    /**
     * FR-022: Send a manual Semaphore SMS due date payment reminder to a specific customer.
     */
    @Transactional
    public SmsLogResponse sendManualReminder(Long customerId) {
        Customer customer = findCustomer(customerId);
        SmsLog log = smsNotificationService.sendDueDateReminder(customer);
        return SmsLogResponse.fromEntity(log);
    }

    private void reconcileCreditTransactions(Customer customer) {
        List<SaleTransaction> openSales = saleTransactionRepository
                .findByCustomerCustomerIdAndSaleTypeAndStatusInOrderByCreatedAtAsc(
                        customer.getCustomerId(),
                        SaleType.CREDIT,
                        List.of(SaleStatus.UNPAID, SaleStatus.PARTIALLY_PAID)
                );

        if (customer.getCurrentBalance().compareTo(BigDecimal.ZERO) == 0) {
            for (SaleTransaction tx : openSales) {
                tx.setStatus(SaleStatus.PAID);
            }
            saleTransactionRepository.saveAll(openSales);
        } else {
            // Walk newest-to-oldest to determine which transactions account for remaining unpaid balance
            BigDecimal remainingDebt = customer.getCurrentBalance();
            for (int i = openSales.size() - 1; i >= 0; i--) {
                SaleTransaction tx = openSales.get(i);
                if (remainingDebt.compareTo(BigDecimal.ZERO) <= 0) {
                    tx.setStatus(SaleStatus.PAID);
                } else if (remainingDebt.compareTo(tx.getTotalAmount()) >= 0) {
                    tx.setStatus(SaleStatus.UNPAID);
                    remainingDebt = remainingDebt.subtract(tx.getTotalAmount());
                } else {
                    tx.setStatus(SaleStatus.PARTIALLY_PAID);
                    remainingDebt = BigDecimal.ZERO;
                }
            }
            saleTransactionRepository.saveAll(openSales);
        }
    }

    private CustomerLedgerResponse buildLedgerResponse(Customer customer) {
        List<CreditLedgerEntry> entries = ledgerEntryRepository
                .findByCustomerCustomerIdOrderByCreatedAtDescLedgerIdDesc(customer.getCustomerId());
        List<SaleTransaction> creditSales = saleTransactionRepository
                .findByCustomerWithItems(customer.getCustomerId(), SaleType.CREDIT);
        List<Payment> payments = paymentRepository
                .findByCustomerCustomerIdOrderByPaidAtDesc(customer.getCustomerId());

        BigDecimal totalCharged = entries.stream()
                .filter(e -> e.getEntryType() == LedgerEntryType.CHARGE)
                .map(CreditLedgerEntry::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalPaid = payments.stream()
                .filter(p -> p.getPaymentStatus() == PaymentStatus.PAID)
                .map(Payment::getAmountPaid)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        boolean hasPaid = totalPaid.compareTo(BigDecimal.ZERO) > 0;
        CustomerResponse customerResp = CustomerResponse.fromEntity(customer, hasPaid);

        List<LedgerEntryResponse> entryResps = entries.stream().map(LedgerEntryResponse::fromEntity).toList();
        List<SaleTransactionResponse> saleResps = creditSales.stream().map(SaleTransactionResponse::fromEntity).toList();
        List<PaymentResponse> paymentResps = payments.stream()
                .map(p -> PaymentResponse.fromEntity(p, customer.getCurrentBalance(), null))
                .toList();

        return new CustomerLedgerResponse(customerResp, totalCharged, totalPaid, entryResps, saleResps, paymentResps);
    }

    private boolean hasPaidPayments(Long customerId) {
        return paymentRepository.findByCustomerCustomerIdOrderByPaidAtDesc(customerId).stream()
                .anyMatch(p -> p.getPaymentStatus() == PaymentStatus.PAID);
    }

    private Customer findCustomer(Long customerId) {
        return customerRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with ID: " + customerId));
    }
}
