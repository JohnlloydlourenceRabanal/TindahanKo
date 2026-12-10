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

import java.util.Map;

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
    public ResponseEntity<Map<String, Object>> listSales(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) Long customerId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(saleService.listSalesPaginated(type, customerId, page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<SaleTransactionResponse> getSale(@PathVariable Long id) {
        return ResponseEntity.ok(saleService.getSaleById(id));
    }
}
