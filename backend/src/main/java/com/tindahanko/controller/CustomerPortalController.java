package com.tindahanko.controller;

import com.tindahanko.dto.CustomerLedgerResponse;
import com.tindahanko.dto.PaymentRequest;
import com.tindahanko.dto.PaymentResponse;
import com.tindahanko.entity.User;
import com.tindahanko.exception.ResourceNotFoundException;
import com.tindahanko.repository.UserRepository;
import com.tindahanko.security.UserPrincipal;
import com.tindahanko.service.CustomerService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api")
public class CustomerPortalController {

    private final CustomerService customerService;
    private final UserRepository userRepository;

    public CustomerPortalController(CustomerService customerService, UserRepository userRepository) {
        this.customerService = customerService;
        this.userRepository = userRepository;
    }

    /**
     * FR-017, FR-018, FR-019, FR-020: Public Balance Portal lookup by registered 11-digit Philippine mobile number.
     */
    @GetMapping("/portal/balance")
    public ResponseEntity<CustomerLedgerResponse> lookupBalanceByMobile(@RequestParam String mobileNumber) {
        return ResponseEntity.ok(customerService.getCustomerPortalByMobile(mobileNumber));
    }

    /**
     * Authenticated Store Customer Balance Portal matched automatically to logged-in user's mobile number.
     */
    @GetMapping("/customer/portal")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<Map<String, Object>> getMyPortal(@AuthenticationPrincipal UserPrincipal principal) {
        User user = userRepository.findById(principal.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));

        Optional<CustomerLedgerResponse> ledgerOpt = customerService.findCustomerPortalForUser(user);
        Map<String, Object> response = new HashMap<>();
        response.put("linked", ledgerOpt.isPresent());
        response.put("mobileNumber", user.getMobileNumber());
        response.put("customerName", user.getFullName());
        if (ledgerOpt.isPresent()) {
            response.put("portal", ledgerOpt.get());
        } else {
            response.put("message", "No utang ledger profile is linked to your mobile number (" + user.getMobileNumber() + ") yet.");
        }
        return ResponseEntity.ok(response);
    }

    /**
     * ID-scoped Customer Portal endpoint enforcing strict ownership so a logged-in customer
     * cannot access another customer's credit ledger by changing {customerId} in the URL.
     */
    @GetMapping("/customer/portal/{customerId}")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<CustomerLedgerResponse> getMyPortalByCustomerId(
            @PathVariable Long customerId,
            @AuthenticationPrincipal UserPrincipal principal) {
        User user = userRepository.findById(principal.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
        return ResponseEntity.ok(customerService.getAuthenticatedCustomerPortalById(user, customerId));
    }

    /**
     * Authenticated Store Customer online repayment endpoint (GCash / Maya).
     */
    @PostMapping("/customer/portal/payments")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<PaymentResponse> submitOnlinePayment(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody PaymentRequest request) {
        User user = userRepository.findById(principal.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
        PaymentResponse response = customerService.recordOnlineCustomerPayment(user, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
