package com.tindahanko.service;

import com.tindahanko.dto.AnalyticsResponse;
import com.tindahanko.dto.CustomerResponse;
import com.tindahanko.entity.*;
import com.tindahanko.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class AnalyticsService {

    private final ProductRepository productRepository;
    private final CustomerRepository customerRepository;
    private final SaleTransactionRepository saleTransactionRepository;
    private final PaymentRepository paymentRepository;

    public AnalyticsService(ProductRepository productRepository,
                            CustomerRepository customerRepository,
                            SaleTransactionRepository saleTransactionRepository,
                            PaymentRepository paymentRepository) {
        this.productRepository = productRepository;
        this.customerRepository = customerRepository;
        this.saleTransactionRepository = saleTransactionRepository;
        this.paymentRepository = paymentRepository;
    }

    @Transactional(readOnly = true)
    public AnalyticsResponse getAnalytics() {
        List<Product> products = productRepository.findByActiveTrueOrderByProductNameAsc();
        List<Customer> customers = customerRepository.findAllByOrderByFullNameAsc();
        List<SaleTransaction> sales = saleTransactionRepository.findAllWithItemsAndCustomerOrderByCreatedAtDesc();
        List<Payment> paidPayments = paymentRepository.findByPaymentStatusOrderByPaidAtDesc(PaymentStatus.PAID);

        LocalDate today = LocalDate.now();

        BigDecimal todayCash = BigDecimal.ZERO;
        BigDecimal todayCredit = BigDecimal.ZERO;
        BigDecimal totalSales = BigDecimal.ZERO;
        BigDecimal totalCreditIssued = BigDecimal.ZERO;

        // 7-day trend buckets
        DateTimeFormatter isoFmt = DateTimeFormatter.ISO_LOCAL_DATE;
        DateTimeFormatter labelFmt = DateTimeFormatter.ofPattern("MMM dd");
        Map<LocalDate, BigDecimal> dailyCash = new LinkedHashMap<>();
        Map<LocalDate, BigDecimal> dailyCredit = new LinkedHashMap<>();
        Map<LocalDate, Long> dailyCount = new LinkedHashMap<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            dailyCash.put(d, BigDecimal.ZERO);
            dailyCredit.put(d, BigDecimal.ZERO);
            dailyCount.put(d, 0L);
        }

        // Top selling products accumulator
        Map<Long, long[]> productUnits = new HashMap<>();
        Map<Long, BigDecimal> productRevenue = new HashMap<>();
        Map<Long, String> productNames = new HashMap<>();
        Map<Long, String> productCategories = new HashMap<>();

        for (SaleTransaction tx : sales) {
            totalSales = totalSales.add(tx.getTotalAmount());
            if (tx.getSaleType() == SaleType.CREDIT) {
                totalCreditIssued = totalCreditIssued.add(tx.getTotalAmount());
            }

            LocalDate txDate = tx.getCreatedAt().toLocalDate();
            if (txDate.equals(today)) {
                if (tx.getSaleType() == SaleType.CASH) {
                    todayCash = todayCash.add(tx.getTotalAmount());
                } else {
                    todayCredit = todayCredit.add(tx.getTotalAmount());
                }
            }

            if (dailyCount.containsKey(txDate)) {
                dailyCount.put(txDate, dailyCount.get(txDate) + 1);
                if (tx.getSaleType() == SaleType.CASH) {
                    dailyCash.put(txDate, dailyCash.get(txDate).add(tx.getTotalAmount()));
                } else {
                    dailyCredit.put(txDate, dailyCredit.get(txDate).add(tx.getTotalAmount()));
                }
            }

            for (TransactionItem item : tx.getItems()) {
                Long pid = item.getProduct() != null ? item.getProduct().getProductId() : -1L;
                productUnits.computeIfAbsent(pid, k -> new long[]{0L})[0] += item.getQuantity();
                productRevenue.merge(pid, item.getSubtotal(), BigDecimal::add);
                productNames.putIfAbsent(pid, item.getProductNameSnapshot());
                productCategories.putIfAbsent(pid,
                        item.getProduct() != null ? item.getProduct().getCategory() : "General");
            }
        }

        BigDecimal totalRepayments = paidPayments.stream()
                .map(Payment::getAmountPaid)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalOutstanding = customers.stream()
                .map(Customer::getCurrentBalance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Collection rate = totalRepayments / (totalRepayments + totalOutstanding) * 100
        BigDecimal totalCreditBasis = totalRepayments.add(totalOutstanding);
        double collectionRate = 100.0;
        if (totalCreditBasis.compareTo(BigDecimal.ZERO) > 0) {
            collectionRate = totalRepayments.multiply(BigDecimal.valueOf(100))
                    .divide(totalCreditBasis, 1, RoundingMode.HALF_UP)
                    .doubleValue();
        }

        BigDecimal costVal = products.stream()
                .map(p -> p.getCostPrice().multiply(BigDecimal.valueOf(p.getStockQty())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal retailVal = products.stream()
                .map(p -> p.getUnitPrice().multiply(BigDecimal.valueOf(p.getStockQty())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        long lowStock = products.stream().filter(p -> "LOW_STOCK".equals(p.getStockStatus())).count();
        long outOfStock = products.stream().filter(p -> "OUT_OF_STOCK".equals(p.getStockStatus())).count();
        long activeDebtors = customers.stream().filter(c -> c.getCurrentBalance().compareTo(BigDecimal.ZERO) > 0).count();
        long overdueDebtors = customers.stream().filter(Customer::isOverdue).count();

        List<AnalyticsResponse.DailySalesPoint> trend = new ArrayList<>();
        for (LocalDate d : dailyCount.keySet()) {
            BigDecimal c = dailyCash.get(d);
            BigDecimal cr = dailyCredit.get(d);
            trend.add(new AnalyticsResponse.DailySalesPoint(
                    d.format(isoFmt),
                    d.format(labelFmt),
                    c,
                    cr,
                    c.add(cr),
                    dailyCount.get(d)
            ));
        }

        List<AnalyticsResponse.TopProductItem> topProducts = productUnits.entrySet().stream()
                .map(e -> new AnalyticsResponse.TopProductItem(
                        e.getKey(),
                        productNames.get(e.getKey()),
                        productCategories.get(e.getKey()),
                        e.getValue()[0],
                        productRevenue.get(e.getKey())
                ))
                .sorted(Comparator.comparingLong(AnalyticsResponse.TopProductItem::getTotalUnitsSold).reversed()
                        .thenComparing(AnalyticsResponse.TopProductItem::getTotalRevenue, Comparator.reverseOrder()))
                .limit(8)
                .toList();

        Set<Long> customersWithPayments = new HashSet<>();
        for (Payment p : paidPayments) {
            customersWithPayments.add(p.getCustomer().getCustomerId());
        }

        List<CustomerResponse> topUnpaid = customers.stream()
                .filter(c -> c.getCurrentBalance().compareTo(BigDecimal.ZERO) > 0)
                .sorted(Comparator.comparing(Customer::getCurrentBalance).reversed())
                .limit(10)
                .map(c -> CustomerResponse.fromEntity(c, customersWithPayments.contains(c.getCustomerId())))
                .toList();

        AnalyticsResponse resp = new AnalyticsResponse();
        resp.setTodaySalesRevenue(todayCash.add(todayCredit));
        resp.setTodayCashSales(todayCash);
        resp.setTodayCreditSales(todayCredit);
        resp.setTotalSalesRevenue(totalSales);
        resp.setTotalOutstandingReceivables(totalOutstanding);
        resp.setTotalCreditIssued(totalCreditIssued);
        resp.setTotalRepaymentsCollected(totalRepayments);
        resp.setCollectionRate(collectionRate);
        resp.setInventoryCostValuation(costVal);
        resp.setInventoryRetailValuation(retailVal);
        resp.setTotalProducts(products.size());
        resp.setLowStockCount(lowStock);
        resp.setOutOfStockCount(outOfStock);
        resp.setTotalCustomers(customers.size());
        resp.setActiveDebtorsCount(activeDebtors);
        resp.setOverdueDebtorsCount(overdueDebtors);
        resp.setDailySalesTrend(trend);
        resp.setTopSellingProducts(topProducts);
        resp.setTopUnpaidCustomers(topUnpaid);
        return resp;
    }
}
