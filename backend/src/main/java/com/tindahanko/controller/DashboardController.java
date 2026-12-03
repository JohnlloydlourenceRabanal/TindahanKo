package com.tindahanko.controller;

import com.tindahanko.dto.*;
import com.tindahanko.entity.User;
import com.tindahanko.repository.ProductRepository;
import com.tindahanko.repository.UserRepository;
import com.tindahanko.service.AnalyticsService;
import com.tindahanko.service.AuthService;
import com.tindahanko.service.CustomerService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@RestController
@RequestMapping("/api")
public class DashboardController {

    private static final DateTimeFormatter DUE_FMT = DateTimeFormatter.ofPattern("MMM dd, yyyy");

    private final AuthService authService;
    private final AnalyticsService analyticsService;
    private final CustomerService customerService;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;

    public DashboardController(AuthService authService,
                               AnalyticsService analyticsService,
                               CustomerService customerService,
                               ProductRepository productRepository,
                               UserRepository userRepository) {
        this.authService = authService;
        this.analyticsService = analyticsService;
        this.customerService = customerService;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
    }

    /**
     * Store Owner (Admin) Dashboard endpoint
     * Strictly restricted to users with ROLE_STORE_OWNER
     */
    @GetMapping("/owner/dashboard")
    @PreAuthorize("hasRole('STORE_OWNER')")
    public ResponseEntity<Map<String, Object>> getOwnerDashboard(Authentication authentication) {
        UserDTO user = authService.getCurrentUser(authentication.getName());
        AnalyticsResponse analytics = analyticsService.getAnalytics();

        List<ProductResponse> lowStockItems = productRepository.findLowStockActiveProducts().stream()
                .limit(6)
                .map(ProductResponse::fromEntity)
                .toList();

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalProducts", analytics.getTotalProducts());
        stats.put("lowStockCount", analytics.getLowStockCount() + analytics.getOutOfStockCount());
        stats.put("outOfStockCount", analytics.getOutOfStockCount());
        stats.put("totalReceivables", String.format("PHP %,.2f", analytics.getTotalOutstandingReceivables()));
        stats.put("totalReceivablesNumeric", analytics.getTotalOutstandingReceivables());
        stats.put("activeDebtorsCount", analytics.getActiveDebtorsCount());
        stats.put("overdueDebtorsCount", analytics.getOverdueDebtorsCount());
        stats.put("totalCustomers", analytics.getTotalCustomers());
        stats.put("todaySalesRevenue", String.format("PHP %,.2f", analytics.getTodaySalesRevenue()));
        stats.put("todaySalesRevenueNumeric", analytics.getTodaySalesRevenue());
        stats.put("todayCashSales", analytics.getTodayCashSales());
        stats.put("todayCreditSales", analytics.getTodayCreditSales());
        stats.put("collectionRate", analytics.getCollectionRate());
        stats.put("inventoryRetailValuation", analytics.getInventoryRetailValuation());
        stats.put("inventoryCostValuation", analytics.getInventoryCostValuation());

        Map<String, Object> data = new HashMap<>();
        data.put("role", "STORE_OWNER");
        data.put("title", "Sari-Sari Store Owner Command Center");
        data.put("ownerName", user.getFullName());
        data.put("username", user.getUsername());
        data.put("mobileNumber", user.getMobileNumber());
        data.put("serverTime", LocalDateTime.now());
        data.put("stats", stats);
        data.put("lowStockItems", lowStockItems);
        data.put("topDebtors", analytics.getTopUnpaidCustomers());
        data.put("message", "Operational");

        return ResponseEntity.ok(data);
    }

    /**
     * Store Customer (Borrower) Dashboard endpoint
     * Strictly restricted to users with ROLE_CUSTOMER
     */
    @GetMapping("/customer/dashboard")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<Map<String, Object>> getCustomerDashboard(Authentication authentication) {
        UserDTO userDto = authService.getCurrentUser(authentication.getName());
        User userEntity = userRepository.findByUsername(authentication.getName())
                .orElseThrow(() -> new IllegalArgumentException("User not found."));

        Optional<CustomerLedgerResponse> portalOpt = customerService.findCustomerPortalForUser(userEntity);

        Map<String, Object> overview = new LinkedHashMap<>();
        if (portalOpt.isPresent()) {
            CustomerResponse c = portalOpt.get().getCustomer();
            overview.put("currentUtangBalance", String.format("PHP %,.2f", c.getCurrentBalance()));
            overview.put("currentUtangBalanceNumeric", c.getCurrentBalance());
            overview.put("creditLimit", String.format("PHP %,.2f", c.getCreditLimit()));
            overview.put("creditLimitNumeric", c.getCreditLimit());
            overview.put("availableCredit", String.format("PHP %,.2f", c.getAvailableCredit()));
            overview.put("dueDate", c.getDueDate() != null ? c.getDueDate().format(DUE_FMT) : "No active due date");
            overview.put("overdue", c.isOverdue());
            overview.put("paymentStatus", c.getPaymentStatus());
            overview.put("utilizationPercent", c.getUtilizationPercent());
        } else {
            overview.put("currentUtangBalance", "PHP 0.00");
            overview.put("currentUtangBalanceNumeric", 0);
            overview.put("creditLimit", "Not assigned yet");
            overview.put("creditLimitNumeric", 0);
            overview.put("availableCredit", "PHP 0.00");
            overview.put("dueDate", "No active due date");
            overview.put("overdue", false);
            overview.put("paymentStatus", "No Credit Profile");
            overview.put("utilizationPercent", 0);
        }

        Map<String, Object> data = new HashMap<>();
        data.put("role", "CUSTOMER");
        data.put("title", "Customer Utang & Balance Portal");
        data.put("customerName", userDto.getFullName());
        data.put("username", userDto.getUsername());
        data.put("mobileNumber", userDto.getMobileNumber());
        data.put("serverTime", LocalDateTime.now());
        data.put("accountOverview", overview);
        data.put("linked", portalOpt.isPresent());
        portalOpt.ifPresent(ledger -> data.put("portal", ledger));
        data.put("message", "Operational");

        return ResponseEntity.ok(data);
    }
}
