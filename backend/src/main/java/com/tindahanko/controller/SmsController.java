package com.tindahanko.controller;

import com.tindahanko.service.SmsNotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/owner/sms")
@PreAuthorize("hasRole('STORE_OWNER')")
public class SmsController {

    private final SmsNotificationService smsNotificationService;

    public SmsController(SmsNotificationService smsNotificationService) {
        this.smsNotificationService = smsNotificationService;
    }

    @GetMapping("/logs")
    public ResponseEntity<Map<String, Object>> getSmsLogs(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(smsNotificationService.getSmsLogs(type, status, page, size));
    }

    @PostMapping("/remind-overdue")
    public ResponseEntity<Map<String, Object>> sendOverdueReminders() {
        return ResponseEntity.ok(smsNotificationService.sendRemindersToDueAndOverdueCustomers());
    }

    @PostMapping("/check-low-stock")
    public ResponseEntity<Map<String, Object>> triggerLowStockAlerts() {
        return ResponseEntity.ok(smsNotificationService.sendLowStockAlertsForAllLowItems());
    }
}
