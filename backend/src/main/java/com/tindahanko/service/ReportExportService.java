package com.tindahanko.service;

import com.tindahanko.entity.Customer;
import com.tindahanko.entity.Product;
import com.tindahanko.entity.SaleTransaction;
import com.tindahanko.repository.CustomerRepository;
import com.tindahanko.repository.ProductRepository;
import com.tindahanko.repository.SaleTransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * FR-031 / NFR-006: 1-Click CSV & PDF report exporter for Sales, Inventory, and Receivables.
 */
@Service
public class ReportExportService {

    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final SaleTransactionRepository saleTransactionRepository;
    private final ProductRepository productRepository;
    private final CustomerRepository customerRepository;

    public ReportExportService(SaleTransactionRepository saleTransactionRepository,
                               ProductRepository productRepository,
                               CustomerRepository customerRepository) {
        this.saleTransactionRepository = saleTransactionRepository;
        this.productRepository = productRepository;
        this.customerRepository = customerRepository;
    }

    @Transactional(readOnly = true)
    public byte[] exportCsv(String reportType) {
        String type = normalizeType(reportType);
        StringBuilder sb = new StringBuilder();

        switch (type) {
            case "inventory" -> {
                sb.append("Product ID,Product Name,Category,Cost Price (PHP),Unit Price (PHP),Stock Qty,Reorder Threshold,Status,Cost Valuation (PHP),Retail Valuation (PHP)\n");
                List<Product> products = productRepository.findByActiveTrueOrderByProductNameAsc();
                for (Product p : products) {
                    BigDecimal qty = BigDecimal.valueOf(p.getStockQty());
                    sb.append(p.getProductId()).append(',')
                            .append(csvEscape(p.getProductName())).append(',')
                            .append(csvEscape(p.getCategory())).append(',')
                            .append(p.getCostPrice()).append(',')
                            .append(p.getUnitPrice()).append(',')
                            .append(p.getStockQty()).append(',')
                            .append(p.getReorderThreshold()).append(',')
                            .append(p.getStockStatus()).append(',')
                            .append(p.getCostPrice().multiply(qty)).append(',')
                            .append(p.getUnitPrice().multiply(qty)).append('\n');
                }
            }
            case "receivables" -> {
                sb.append("Customer ID,Full Name,Mobile Number,Address/Note,Credit Limit (PHP),Current Balance (PHP),Available Credit (PHP),Due Date,Overdue\n");
                List<Customer> customers = customerRepository.findAllByOrderByFullNameAsc();
                for (Customer c : customers) {
                    sb.append(c.getCustomerId()).append(',')
                            .append(csvEscape(c.getFullName())).append(',')
                            .append(csvEscape(c.getMobileNumber())).append(',')
                            .append(csvEscape(c.getAddressNote())).append(',')
                            .append(c.getCreditLimit()).append(',')
                            .append(c.getCurrentBalance()).append(',')
                            .append(c.getAvailableCredit()).append(',')
                            .append(c.getDueDate() != null ? c.getDueDate() : "").append(',')
                            .append(c.isOverdue() ? "YES" : "NO").append('\n');
                }
            }
            default -> {
                sb.append("Transaction ID,Date/Time,Sale Type,Customer,Items,Total Amount (PHP),Status\n");
                List<SaleTransaction> sales = saleTransactionRepository.findAllWithItemsAndCustomerOrderByCreatedAtDesc();
                for (SaleTransaction tx : sales) {
                    String itemsDesc = tx.getItems().stream()
                            .map(i -> i.getQuantity() + "x " + i.getProductNameSnapshot())
                            .reduce((a, b) -> a + "; " + b)
                            .orElse("");
                    String custName = tx.getCustomer() != null ? tx.getCustomer().getFullName() : "Walk-in Cash";
                    sb.append(tx.getTransactionId()).append(',')
                            .append(tx.getCreatedAt().format(TS_FMT)).append(',')
                            .append(tx.getSaleType().name()).append(',')
                            .append(csvEscape(custName)).append(',')
                            .append(csvEscape(itemsDesc)).append(',')
                            .append(tx.getTotalAmount()).append(',')
                            .append(tx.getStatus().name()).append('\n');
                }
            }
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Transactional(readOnly = true)
    public byte[] exportPdf(String reportType) {
        String type = normalizeType(reportType);
        String title;
        List<String> lines = new ArrayList<>();
        lines.add("Generated: " + LocalDateTime.now().format(TS_FMT) + " | TindahanKo Sari-Sari Store Management");
        lines.add("------------------------------------------------------------------------------------------");

        switch (type) {
            case "inventory" -> {
                title = "TindahanKo - Inventory & Stock Valuation Report";
                List<Product> products = productRepository.findByActiveTrueOrderByProductNameAsc();
                BigDecimal totalCost = BigDecimal.ZERO;
                BigDecimal totalRetail = BigDecimal.ZERO;
                lines.add(String.format("%-26s %-14s %9s %9s %5s %5s %-12s",
                        "Product Name", "Category", "Cost", "Price", "Qty", "Min", "Status"));
                lines.add("------------------------------------------------------------------------------------------");
                for (Product p : products) {
                    BigDecimal qty = BigDecimal.valueOf(p.getStockQty());
                    totalCost = totalCost.add(p.getCostPrice().multiply(qty));
                    totalRetail = totalRetail.add(p.getUnitPrice().multiply(qty));
                    lines.add(String.format("%-26s %-14s %9.2f %9.2f %5d %5d %-12s",
                            truncate(p.getProductName(), 25),
                            truncate(p.getCategory(), 13),
                            p.getCostPrice(),
                            p.getUnitPrice(),
                            p.getStockQty(),
                            p.getReorderThreshold(),
                            p.getStockStatus()));
                }
                lines.add("------------------------------------------------------------------------------------------");
                lines.add(String.format("Total Active Products: %d | Cost Valuation: PHP %.2f | Retail Valuation: PHP %.2f",
                        products.size(), totalCost, totalRetail));
            }
            case "receivables" -> {
                title = "TindahanKo - Customer Utang Receivables Report";
                List<Customer> customers = customerRepository.findAllByOrderByFullNameAsc();
                BigDecimal totalReceivables = BigDecimal.ZERO;
                lines.add(String.format("%-24s %-13s %11s %11s %-12s %-8s",
                        "Customer Name", "Mobile", "Credit Lim", "Utang Bal", "Due Date", "Status"));
                lines.add("------------------------------------------------------------------------------------------");
                for (Customer c : customers) {
                    totalReceivables = totalReceivables.add(c.getCurrentBalance());
                    String status = c.getCurrentBalance().compareTo(BigDecimal.ZERO) == 0
                            ? "PAID" : (c.isOverdue() ? "OVERDUE" : "UNPAID");
                    lines.add(String.format("%-24s %-13s %11.2f %11.2f %-12s %-8s",
                            truncate(c.getFullName(), 23),
                            c.getMobileNumber(),
                            c.getCreditLimit(),
                            c.getCurrentBalance(),
                            c.getDueDate() != null ? c.getDueDate().toString() : "N/A",
                            status));
                }
                lines.add("------------------------------------------------------------------------------------------");
                lines.add(String.format("Total Registered Customers: %d | Total Outstanding Utang: PHP %.2f",
                        customers.size(), totalReceivables));
            }
            default -> {
                title = "TindahanKo - Sales Transactions Report";
                List<SaleTransaction> sales = saleTransactionRepository.findAllWithItemsAndCustomerOrderByCreatedAtDesc();
                BigDecimal grandTotal = BigDecimal.ZERO;
                lines.add(String.format("%-6s %-16s %-7s %-22s %11s %-14s",
                        "ID", "Date/Time", "Type", "Customer", "Total (PHP)", "Status"));
                lines.add("------------------------------------------------------------------------------------------");
                for (SaleTransaction tx : sales) {
                    grandTotal = grandTotal.add(tx.getTotalAmount());
                    String cust = tx.getCustomer() != null ? tx.getCustomer().getFullName() : "Walk-in Cash";
                    lines.add(String.format("#%-5d %-16s %-7s %-22s %11.2f %-14s",
                            tx.getTransactionId(),
                            tx.getCreatedAt().format(TS_FMT),
                            tx.getSaleType().name(),
                            truncate(cust, 21),
                            tx.getTotalAmount(),
                            tx.getStatus().name()));
                }
                lines.add("------------------------------------------------------------------------------------------");
                lines.add(String.format("Total Transactions: %d | Cumulative Sales Revenue: PHP %.2f",
                        sales.size(), grandTotal));
            }
        }

        return buildMinimalPdf(title, lines);
    }

    private String normalizeType(String reportType) {
        if (reportType == null) return "sales";
        String clean = reportType.trim().toLowerCase();
        return switch (clean) {
            case "inventory", "receivables", "sales" -> clean;
            default -> throw new IllegalArgumentException("Invalid report type. Supported types: sales, inventory, receivables.");
        };
    }

    private String csvEscape(String value) {
        if (value == null) return "";
        String escaped = value.replace("\"", "\"\"");
        if (escaped.contains(",") || escaped.contains("\"") || escaped.contains("\n")) {
            return "\"" + escaped + "\"";
        }
        return escaped;
    }

    private String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max - 2) + "..";
    }

    /**
     * Generates a standards-compliant PDF 1.4 document with clean monospace tabular layout
     * and automatic multi-page pagination (zero external dependencies).
     */
    private byte[] buildMinimalPdf(String title, List<String> lines) {
        int linesPerPage = 48;
        List<List<String>> pages = new ArrayList<>();
        for (int i = 0; i < lines.size(); i += linesPerPage) {
            pages.add(lines.subList(i, Math.min(i + linesPerPage, lines.size())));
        }
        if (pages.isEmpty()) {
            pages.add(List.of("No records available."));
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        List<Integer> offsets = new ArrayList<>();
        writeAscii(out, "%PDF-1.4\n");

        int pageCount = pages.size();
        // Object IDs:
        // 1 = Catalog, 2 = Pages, 3 = Font (Courier), 4 = FontBold (Helvetica-Bold)
        // For each page i (0..pageCount-1): PageObj = 5 + i*2, ContentObj = 6 + i*2
        offsets.add(out.size());
        writeAscii(out, "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n");

        StringBuilder kids = new StringBuilder();
        for (int i = 0; i < pageCount; i++) {
            kids.append(5 + i * 2).append(" 0 R ");
        }
        offsets.add(out.size());
        writeAscii(out, "2 0 obj\n<< /Type /Pages /Kids [ " + kids + "] /Count " + pageCount + " >>\nendobj\n");

        offsets.add(out.size());
        writeAscii(out, "3 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Courier >>\nendobj\n");

        offsets.add(out.size());
        writeAscii(out, "4 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold >>\nendobj\n");

        for (int i = 0; i < pageCount; i++) {
            int pageObjId = 5 + i * 2;
            int contentObjId = 6 + i * 2;

            offsets.add(out.size());
            writeAscii(out, pageObjId + " 0 obj\n"
                    + "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] "
                    + "/Resources << /Font << /F1 3 0 R /F2 4 0 R >> >> "
                    + "/Contents " + contentObjId + " 0 R >>\nendobj\n");

            StringBuilder stream = new StringBuilder();
            stream.append("BT\n");
            stream.append("/F2 14 Tf\n");
            stream.append("40 752 Td\n");
            stream.append("(").append(pdfEscape(title)).append(") Tj\n");
            stream.append("/F1 8.5 Tf\n");
            stream.append("0 -22 Td\n");
            stream.append("13 TL\n");
            for (String line : pages.get(i)) {
                stream.append("(").append(pdfEscape(line)).append(") Tj T*\n");
            }
            stream.append("/F1 8 Tf\n");
            stream.append("0 -10 Td\n");
            stream.append("(Page ").append(i + 1).append(" of ").append(pageCount).append(") Tj\n");
            stream.append("ET\n");

            byte[] streamBytes = stream.toString().getBytes(StandardCharsets.ISO_8859_1);
            offsets.add(out.size());
            writeAscii(out, contentObjId + " 0 obj\n<< /Length " + streamBytes.length + " >>\nstream\n");
            out.writeBytes(streamBytes);
            writeAscii(out, "endstream\nendobj\n");
        }

        int xrefOffset = out.size();
        writeAscii(out, "xref\n0 " + (offsets.size() + 1) + "\n");
        writeAscii(out, "0000000000 65535 f \n");
        for (int off : offsets) {
            writeAscii(out, String.format("%010d 00000 n \n", off));
        }
        writeAscii(out, "trailer\n<< /Size " + (offsets.size() + 1) + " /Root 1 0 R >>\n");
        writeAscii(out, "startxref\n" + xrefOffset + "\n%%EOF\n");
        return out.toByteArray();
    }

    private void writeAscii(ByteArrayOutputStream out, String s) {
        out.writeBytes(s.getBytes(StandardCharsets.ISO_8859_1));
    }

    private String pdfEscape(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder();
        for (char ch : s.toCharArray()) {
            if (ch == '(' || ch == ')' || ch == '\\') {
                sb.append('\\').append(ch);
            } else if (ch >= 32 && ch <= 126) {
                sb.append(ch);
            } else {
                sb.append(' ');
            }
        }
        return sb.toString();
    }
}
