package com.tindahanko.controller;

import com.tindahanko.dto.CreateSaleRequest;
import com.tindahanko.dto.SaleTransactionResponse;
import com.tindahanko.security.UserPrincipal;
import com.tindahanko.service.SaleService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/owner/sales")
@PreAuthorize("hasRole('STORE_OWNER')")
public class SaleController {

    private final SaleService saleService;

    public SaleController(SaleService saleService) {
        this.saleService = saleService;
    }

    @PostMapping
    public ResponseEntity<SaleTransactionResponse> createSale(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateSaleRequest request) {
        SaleTransactionResponse response = saleService.createSale(principal.getUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<List<SaleTransactionResponse>> listSales(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) Long customerId) {
        return ResponseEntity.ok(saleService.listSales(type, customerId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<SaleTransactionResponse> getSale(@PathVariable Long id) {
        return ResponseEntity.ok(saleService.getSaleById(id));
    }
}
