package com.tindahanko.service;

import com.tindahanko.dto.CreateSaleRequest;
import com.tindahanko.dto.SaleItemRequest;
import com.tindahanko.dto.SaleTransactionResponse;
import com.tindahanko.entity.*;
import com.tindahanko.exception.ResourceNotFoundException;
import com.tindahanko.repository.*;
import com.tindahanko.util.PaginationUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
public class SaleService {

    private final SaleTransactionRepository saleTransactionRepository;
    private final ProductRepository productRepository;
    private final CustomerRepository customerRepository;
    private final CreditLedgerEntryRepository ledgerEntryRepository;
    private final UserRepository userRepository;
    private final SmsNotificationService smsNotificationService;

    public SaleService(SaleTransactionRepository saleTransactionRepository,
                       ProductRepository productRepository,
                       CustomerRepository customerRepository,
                       CreditLedgerEntryRepository ledgerEntryRepository,
                       UserRepository userRepository,
                       SmsNotificationService smsNotificationService) {
        this.saleTransactionRepository = saleTransactionRepository;
        this.productRepository = productRepository;
        this.customerRepository = customerRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.userRepository = userRepository;
        this.smsNotificationService = smsNotificationService;
    }

    /**
     * FR-007, FR-008, FR-009, FR-010, FR-011, FR-014, FR-021, FR-023, NFR-010 (ACID rollback).
     */
    @Transactional
    public SaleTransactionResponse createSale(Long ownerUserId, CreateSaleRequest request) {
        User owner = userRepository.findById(ownerUserId)
                .orElseThrow(() -> new IllegalArgumentException("Store Owner account not found."));

        SaleType saleType;
        try {
            saleType = SaleType.valueOf(request.getSaleType().trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Sale type must be either CASH or CREDIT.");
        }

        Customer customer = null;
        if (saleType == SaleType.CREDIT) {
            if (request.getCustomerId() == null) {
                throw new IllegalArgumentException("A registered customer must be selected for a Credit (Utang) sale.");
            }
            customer = customerRepository.findById(request.getCustomerId())
                    .orElseThrow(() -> new ResourceNotFoundException("Selected customer not found with ID: " + request.getCustomerId()));
        } else if (request.getCustomerId() != null) {
            customer = customerRepository.findById(request.getCustomerId()).orElse(null);
        }

        // Consolidate duplicate product IDs in cart so stock validation is exact
        Map<Long, Integer> consolidatedQty = new LinkedHashMap<>();
        for (SaleItemRequest itemReq : request.getItems()) {
            consolidatedQty.merge(itemReq.getProductId(), itemReq.getQuantity(), Integer::sum);
        }

        SaleStatus initialStatus = (saleType == SaleType.CASH) ? SaleStatus.COMPLETED : SaleStatus.UNPAID;
        SaleTransaction transaction = new SaleTransaction(
                owner,
                customer,
                saleType,
                initialStatus,
                request.getNotes() != null ? request.getNotes().trim() : null
        );

        List<Product> productsToDeduct = new ArrayList<>();
        Map<Long, Integer> deductAmounts = new HashMap<>();

        // Validate all products & stock availability BEFORE mutating anything
        for (Map.Entry<Long, Integer> entry : consolidatedQty.entrySet()) {
            Long productId = entry.getKey();
            int qty = entry.getValue();

            Product product = productRepository.findById(productId)
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found with ID: " + productId));

            if (!Boolean.TRUE.equals(product.getActive())) {
                throw new IllegalArgumentException("Product '" + product.getProductName() + "' is archived and cannot be sold.");
            }

            if (product.getStockQty() < qty) {
                throw new IllegalArgumentException(String.format(
                        "Insufficient stock for '%s'. Requested: %d, Available: %d.",
                        product.getProductName(), qty, product.getStockQty()
                ));
            }

            TransactionItem txItem = new TransactionItem(product, qty);
            transaction.addItem(txItem);
            productsToDeduct.add(product);
            deductAmounts.put(productId, qty);
        }

        BigDecimal totalAmount = transaction.getTotalAmount();

        // FR-011: Block Credit (Utang) sale if it exceeds customer's assigned credit limit
        if (saleType == SaleType.CREDIT && customer != null) {
            if (!customer.canBorrow(totalAmount)) {
                throw new IllegalArgumentException(String.format(
                        "Credit limit exceeded for %s! Current balance: PHP %.2f + New purchase: PHP %.2f = PHP %.2f exceeds assigned limit of PHP %.2f.",
                        customer.getFullName(),
                        customer.getCurrentBalance(),
                        totalAmount,
                        customer.getCurrentBalance().add(totalAmount),
                        customer.getCreditLimit()
                ));
            }
        }

        // Persist SaleTransaction & TransactionItems
        SaleTransaction savedTx = saleTransactionRepository.save(transaction);

        // FR-010: Deduct sold quantities from inventory & collect any newly low-stock products
        List<Product> lowStockTriggered = new ArrayList<>();
        for (Product product : productsToDeduct) {
            int qty = deductAmounts.get(product.getProductId());
            product.deductStockOnSale(qty);
            Product updatedProduct = productRepository.save(product);
            if (updatedProduct.isLowStock()) {
                lowStockTriggered.add(updatedProduct);
            }
        }

        List<String> alertsTriggered = new ArrayList<>();

        // FR-014 & FR-021: Update customer balance, append CreditLedgerEntry, send Utang SMS alert
        if (saleType == SaleType.CREDIT && customer != null) {
            customer.chargeUtang(totalAmount);
            Customer updatedCustomer = customerRepository.save(customer);

            String itemSummary = savedTx.getItems().stream()
                    .map(i -> i.getQuantity() + "x " + i.getProductNameSnapshot())
                    .reduce((a, b) -> a + ", " + b)
                    .orElse("Credit purchase");
            if (itemSummary.length() > 210) {
                itemSummary = itemSummary.substring(0, 207) + "...";
            }

            CreditLedgerEntry ledgerEntry = new CreditLedgerEntry(
                    updatedCustomer,
                    savedTx,
                    null,
                    LedgerEntryType.CHARGE,
                    totalAmount,
                    updatedCustomer.getCurrentBalance(),
                    "Utang Sale #" + savedTx.getTransactionId() + ": " + itemSummary
            );
            ledgerEntryRepository.save(ledgerEntry);

            SmsLog utangSms = smsNotificationService.sendUtangPurchaseAlert(updatedCustomer, totalAmount);
            if (utangSms.getDeliveryStatus() == SmsDeliveryStatus.FAILED) {
                alertsTriggered.add("SMS gateway temporarily unavailable — utang sale saved safely and alert logged for fallback (" + updatedCustomer.getMobileNumber() + ")");
            } else {
                alertsTriggered.add("Utang SMS alert (" + utangSms.getDeliveryStatus().name() + ") sent to " + updatedCustomer.getMobileNumber());
            }
        }

        // FR-023: Send Low Stock SMS alerts for any products at or below reorder threshold
        for (Product lowProd : lowStockTriggered) {
            SmsLog lowSms = smsNotificationService.sendLowStockAlert(lowProd);
            if (lowSms.getDeliveryStatus() == SmsDeliveryStatus.FAILED) {
                alertsTriggered.add("SMS gateway temporarily unavailable — low stock warning logged safely for " + lowProd.getProductName()
                        + " (" + lowProd.getStockQty() + " left)");
            } else {
                alertsTriggered.add("Low stock SMS alert (" + lowSms.getDeliveryStatus().name() + ") triggered for " + lowProd.getProductName()
                        + " (" + lowProd.getStockQty() + " left)");
            }
        }

        SaleTransactionResponse response = SaleTransactionResponse.fromEntity(savedTx);
        response.setAlertsTriggered(alertsTriggered);
        return response;
    }

    @Transactional(readOnly = true)
    public List<SaleTransactionResponse> listSales(String saleTypeFilter, Long customerId) {
        List<SaleTransaction> all = saleTransactionRepository.findAllWithItemsAndCustomerOrderByCreatedAtDesc();

        return all.stream()
                .filter(tx -> saleTypeFilter == null || saleTypeFilter.isBlank() || "ALL".equalsIgnoreCase(saleTypeFilter)
                        || tx.getSaleType().name().equalsIgnoreCase(saleTypeFilter))
                .filter(tx -> customerId == null
                        || (tx.getCustomer() != null && tx.getCustomer().getCustomerId().equals(customerId)))
                .map(SaleTransactionResponse::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> listSalesPaginated(String saleTypeFilter, Long customerId, int page, int size) {
        List<SaleTransactionResponse> filtered = listSales(saleTypeFilter, customerId);
        Map<String, Object> result = new HashMap<>();
        List<SaleTransactionResponse> pagedSales = PaginationUtils.paginate(filtered, page, size, result);
        result.put("sales", pagedSales);
        return result;
    }

    @Transactional(readOnly = true)
    public SaleTransactionResponse getSaleById(Long transactionId) {
        SaleTransaction tx = saleTransactionRepository.findById(transactionId)
                .orElseThrow(() -> new ResourceNotFoundException("Sale transaction not found with ID: " + transactionId));
        return SaleTransactionResponse.fromEntity(tx);
    }
}
