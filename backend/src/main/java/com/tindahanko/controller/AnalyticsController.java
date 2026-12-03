package com.tindahanko.controller;

import com.tindahanko.dto.AnalyticsResponse;
import com.tindahanko.service.AnalyticsService;
import com.tindahanko.service.ReportExportService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/owner/analytics")
@PreAuthorize("hasRole('STORE_OWNER')")
public class AnalyticsController {

    private final AnalyticsService analyticsService;
    private final ReportExportService reportExportService;

    public AnalyticsController(AnalyticsService analyticsService,
                               ReportExportService reportExportService) {
        this.analyticsService = analyticsService;
        this.reportExportService = reportExportService;
    }

    @GetMapping
    public ResponseEntity<AnalyticsResponse> getAnalytics() {
        return ResponseEntity.ok(analyticsService.getAnalytics());
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportReport(
            @RequestParam(defaultValue = "sales") String type,
            @RequestParam(defaultValue = "csv") String format) {

        String cleanFormat = format.trim().toLowerCase();
        String cleanType = type.trim().toLowerCase();
        String dateStamp = LocalDate.now().toString();

        if ("pdf".equals(cleanFormat)) {
            byte[] pdfBytes = reportExportService.exportPdf(cleanType);
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"tindahanko-" + cleanType + "-" + dateStamp + ".pdf\"")
                    .contentType(MediaType.APPLICATION_PDF)
                    .body(pdfBytes);
        } else if ("csv".equals(cleanFormat)) {
            byte[] csvBytes = reportExportService.exportCsv(cleanType);
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"tindahanko-" + cleanType + "-" + dateStamp + ".csv\"")
                    .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                    .body(csvBytes);
        } else {
            throw new IllegalArgumentException("Unsupported export format '" + format + "'. Supported formats: csv, pdf.");
        }
    }
}
