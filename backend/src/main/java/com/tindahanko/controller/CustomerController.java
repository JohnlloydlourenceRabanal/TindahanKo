package com.tindahanko.controller;

import com.tindahanko.dto.*;
import com.tindahanko.security.UserPrincipal;
import com.tindahanko.service.CustomerService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/owner/customers")
@PreAuthorize("hasRole('STORE_OWNER')")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> listCustomers(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String filter,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(customerService.listCustomers(search, filter, page, size));
    }

    @GetMapping("/lookup-by-mobile")
    public ResponseEntity<Map<String, Object>> lookupRegisteredUserByMobile(@RequestParam String mobileNumber) {
        return ResponseEntity.ok(customerService.lookupRegisteredUserByMobile(mobileNumber));
    }

    @GetMapping("/{id}")
    public ResponseEntity<CustomerResponse> getCustomer(@PathVariable Long id) {
        return ResponseEntity.ok(customerService.getCustomerById(id));
    }

    @PostMapping
    public ResponseEntity<CustomerResponse> createCustomer(@Valid @RequestBody CustomerRequest request) {
        CustomerResponse created = customerService.createCustomer(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<CustomerResponse> updateCustomer(
            @PathVariable Long id,
            @Valid @RequestBody CustomerRequest request) {
        return ResponseEntity.ok(customerService.updateCustomer(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> deleteCustomer(@PathVariable Long id) {
        return ResponseEntity.ok(customerService.deleteCustomer(id));
    }

    @GetMapping("/{id}/ledger")
    public ResponseEntity<CustomerLedgerResponse> getCustomerLedger(@PathVariable Long id) {
        return ResponseEntity.ok(customerService.getCustomerLedger(id));
    }

    @PostMapping("/{id}/payments")
    public ResponseEntity<PaymentResponse> recordPayment(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody PaymentRequest request) {
        PaymentResponse response = customerService.recordPayment(id, principal.getUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/{id}/remind")
    public ResponseEntity<SmsLogResponse> sendReminder(@PathVariable Long id) {
        return ResponseEntity.ok(customerService.sendManualReminder(id));
    }
}
