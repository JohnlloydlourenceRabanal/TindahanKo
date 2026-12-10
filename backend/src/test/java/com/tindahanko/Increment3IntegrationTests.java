package com.tindahanko;

import com.tindahanko.dto.*;
import com.tindahanko.entity.Customer;
import com.tindahanko.entity.Product;
import com.tindahanko.repository.CustomerRepository;
import com.tindahanko.repository.ProductRepository;
import com.tindahanko.repository.SmsLogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("local")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:tindahanko_inc3_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "semaphore.api.key="
})
class Increment3IntegrationTests {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private SmsLogRepository smsLogRepository;

    private MockMvc mockMvc;
    private String ownerJwt;
    private String customerJwt;

    @BeforeEach
    void setUp() throws Exception {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        if (ownerJwt == null) {
            ownerJwt = loginAndExtractToken("admin", "Password123");
        }
        if (customerJwt == null) {
            customerJwt = loginAndExtractToken("customer_ana", "CustPassword123");
        }
    }

    private String loginAndExtractToken(String username, String password) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("username", username, "password", password));
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("token").asText();
    }

    @Test
    void testRbacEnforcementAndIncrement1And2Preservation() throws Exception {
        // Unauthenticated owner access -> 401
        mockMvc.perform(get("/api/owner/products"))
                .andExpect(status().isUnauthorized());

        // Customer trying to access Store Owner endpoints -> 403 Forbidden (NFR-009)
        mockMvc.perform(get("/api/owner/products")
                        .header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/owner/customers")
                        .header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/owner/analytics")
                        .header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isForbidden());

        // Increment 2 profile endpoint remains operational for both roles
        mockMvc.perform(get("/api/user/profile")
                        .header("Authorization", "Bearer " + ownerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("admin"));

        mockMvc.perform(get("/api/customer/dashboard")
                        .header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.linked").value(true));
    }

    @Test
    void testProductCrudStockAdjustmentAndLowStockSmsAlert() throws Exception {
        // FR-002: Create a new product
        ProductRequest createReq = new ProductRequest();
        createReq.setProductName("Milo Activ-Go Sachet 24g");
        createReq.setCategory("Beverages");
        createReq.setCostPrice(new BigDecimal("9.50"));
        createReq.setUnitPrice(new BigDecimal("12.00"));
        createReq.setStockQty(12);
        createReq.setReorderThreshold(5);

        MvcResult createRes = mockMvc.perform(post("/api/owner/products")
                        .header("Authorization", "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.productName").value("Milo Activ-Go Sachet 24g"))
                .andExpect(jsonPath("$.stockStatus").value("IN_STOCK"))
                .andReturn();

        Long productId = objectMapper.readTree(createRes.getResponse().getContentAsString())
                .get("productId").asLong();

        // Duplicate product name rejected with HTTP 409 Conflict
        mockMvc.perform(post("/api/owner/products")
                        .header("Authorization", "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isConflict());

        // FR-003: Edit product price and threshold
        createReq.setUnitPrice(new BigDecimal("13.00"));
        mockMvc.perform(put("/api/owner/products/" + productId)
                        .header("Authorization", "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unitPrice").value(13.00));

        // FR-004 & FR-023: Deduct stock below reorder threshold -> triggers LOW_STOCK SMS alert
        long smsCountBefore = smsLogRepository.count();
        StockAdjustmentRequest deductReq = new StockAdjustmentRequest();
        deductReq.setDelta(-8); // 12 - 8 = 4 <= threshold 5
        deductReq.setReason("Damaged sachets");

        mockMvc.perform(patch("/api/owner/products/" + productId + "/stock")
                        .header("Authorization", "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(deductReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.newStockQty").value(4))
                .andExpect(jsonPath("$.product.lowStock").value(true))
                .andExpect(jsonPath("$.alert").exists());

        assertThat(smsLogRepository.count()).isGreaterThan(smsCountBefore);

        // Negative stock blocked
        StockAdjustmentRequest invalidDeduct = new StockAdjustmentRequest();
        invalidDeduct.setDelta(-10);
        mockMvc.perform(patch("/api/owner/products/" + productId + "/stock")
                        .header("Authorization", "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidDeduct)))
                .andExpect(status().isBadRequest());

        // FR-006: Filter by LOW_STOCK
        mockMvc.perform(get("/api/owner/products?status=LOW_STOCK&search=Milo")
                        .header("Authorization", "Bearer " + ownerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.products[0].productId").value(productId));

        // Delete unused product cleanly
        mockMvc.perform(delete("/api/owner/products/" + productId)
                        .header("Authorization", "Bearer " + ownerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void testPosCashAndCreditSaleCreditLimitBlockAndAcidRollback() throws Exception {
        // Create dedicated product & customer for deterministic POS testing
        ProductRequest prodReq = new ProductRequest();
        prodReq.setProductName("Datu Puti Vinegar 200ml");
        prodReq.setCategory("Condiments");
        prodReq.setCostPrice(new BigDecimal("15.00"));
        prodReq.setUnitPrice(new BigDecimal("25.00"));
        prodReq.setStockQty(10);
        prodReq.setReorderThreshold(3);

        MvcResult pRes = mockMvc.perform(post("/api/owner/products")
                        .header("Authorization", "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(prodReq)))
                .andExpect(status().isCreated())
                .andReturn();
        Long productId = objectMapper.readTree(pRes.getResponse().getContentAsString()).get("productId").asLong();

        CustomerRequest custReq = new CustomerRequest();
        custReq.setFullName("Mang Kanor Test");
        custReq.setMobileNumber("+639198887766");
        custReq.setAddressNote("Purok 5");
        custReq.setCreditLimit(new BigDecimal("100.00"));
        custReq.setDueDate(LocalDate.now().plusDays(5));

        MvcResult cRes = mockMvc.perform(post("/api/owner/customers")
                        .header("Authorization", "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(custReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.mobileNumber").value("09198887766"))
                .andReturn();
        Long customerId = objectMapper.readTree(cRes.getResponse().getContentAsString()).get("customerId").asLong();

        // 1. Cash Sale of 2 units (PHP 50.00) -> stock drops 10 -> 8
        CreateSaleRequest cashReq = new CreateSaleRequest();
        cashReq.setSaleType("CASH");
        cashReq.setItems(List.of(new SaleItemRequest(productId, 2)));

        mockMvc.perform(post("/api/owner/sales")
                        .header("Authorization", "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cashReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalAmount").value(50.00))
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        Product afterCash = productRepository.findById(productId).orElseThrow();
        assertThat(afterCash.getStockQty()).isEqualTo(8);

        // 2. Credit (Utang) Sale of 3 units (PHP 75.00 <= PHP 100.00 limit) -> stock drops 8 -> 5, balance = 75.00
        CreateSaleRequest creditReq = new CreateSaleRequest();
        creditReq.setSaleType("CREDIT");
        creditReq.setCustomerId(customerId);
        creditReq.setItems(List.of(new SaleItemRequest(productId, 3)));

        mockMvc.perform(post("/api/owner/sales")
                        .header("Authorization", "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(creditReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalAmount").value(75.00))
                .andExpect(jsonPath("$.customerUpdatedBalance").value(75.00))
                .andExpect(jsonPath("$.alertsTriggered").isArray());

        assertThat(productRepository.findById(productId).orElseThrow().getStockQty()).isEqualTo(5);
        assertThat(customerRepository.findById(customerId).orElseThrow().getCurrentBalance())
                .isEqualByComparingTo("75.00");

        // 3. FR-011 & NFR-010: Credit Sale exceeding limit (2 units = PHP 50.00; 75 + 50 = 125 > 100) MUST BE BLOCKED & ROLLED BACK
        CreateSaleRequest overflowReq = new CreateSaleRequest();
        overflowReq.setSaleType("CREDIT");
        overflowReq.setCustomerId(customerId);
        overflowReq.setItems(List.of(new SaleItemRequest(productId, 2)));

        mockMvc.perform(post("/api/owner/sales")
                        .header("Authorization", "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(overflowReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Credit limit exceeded")));

        // Verify ACID rollback: stock still 5, balance still 75.00
        assertThat(productRepository.findById(productId).orElseThrow().getStockQty()).isEqualTo(5);
        assertThat(customerRepository.findById(customerId).orElseThrow().getCurrentBalance())
                .isEqualByComparingTo("75.00");

        // 4. FR-013, FR-014, FR-024: Record partial Cash Repayment (PHP 35.00) -> balance becomes 40.00
        PaymentRequest payReq = new PaymentRequest();
        payReq.setAmountPaid(new BigDecimal("35.00"));
        payReq.setNotes("Counter cash payment");

        mockMvc.perform(post("/api/owner/customers/" + customerId + "/payments")
                        .header("Authorization", "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amountPaid").value(35.00))
                .andExpect(jsonPath("$.updatedBalance").value(40.00))
                .andExpect(jsonPath("$.smsStatus").exists());

        // Overpayment rejected
        PaymentRequest overPay = new PaymentRequest();
        overPay.setAmountPaid(new BigDecimal("99.00"));
        mockMvc.perform(post("/api/owner/customers/" + customerId + "/payments")
                        .header("Authorization", "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(overPay)))
                .andExpect(status().isBadRequest());

        // 5. FR-015: Chronological Ledger History shows both PAYMENT and CHARGE entries
        mockMvc.perform(get("/api/owner/customers/" + customerId + "/ledger")
                        .header("Authorization", "Bearer " + ownerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customer.currentBalance").value(40.00))
                .andExpect(jsonPath("$.ledgerEntries.length()").value(2))
                .andExpect(jsonPath("$.creditPurchases.length()").value(1))
                .andExpect(jsonPath("$.payments.length()").value(1));

        // 6. FR-022: Manual SMS Due Date Reminder
        mockMvc.perform(post("/api/owner/customers/" + customerId + "/remind")
                        .header("Authorization", "Bearer " + ownerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messageType").value("DUE_REMINDER"));

        // 7. FR-017..FR-020: Public Customer Balance Portal Lookup (both 09 and +639 formats)
        mockMvc.perform(get("/api/portal/balance?mobileNumber=09198887766"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customer.fullName").value("Mang Kanor Test"))
                .andExpect(jsonPath("$.customer.currentBalance").value(40.00))
                .andExpect(jsonPath("$.creditPurchases[0].items[0].productName").value("Datu Puti Vinegar 200ml"));

        mockMvc.perform(get("/api/portal/balance?mobileNumber=invalid"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void testAnalyticsSmsLogsAndCsvPdfExports() throws Exception {
        // FR-029 & FR-030: Live Analytics
        mockMvc.perform(get("/api/owner/analytics")
                        .header("Authorization", "Bearer " + ownerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProducts").isNumber())
                .andExpect(jsonPath("$.dailySalesTrend.length()").value(7))
                .andExpect(jsonPath("$.topSellingProducts").isArray())
                .andExpect(jsonPath("$.topUnpaidCustomers").isArray());

        // FR-025: SMS Logs endpoint
        mockMvc.perform(get("/api/owner/sms/logs")
                        .header("Authorization", "Bearer " + ownerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.logs").isArray())
                .andExpect(jsonPath("$.summary.total").isNumber());

        // FR-031: 1-Click CSV Exports
        for (String type : List.of("sales", "inventory", "receivables")) {
            MvcResult csvRes = mockMvc.perform(get("/api/owner/analytics/export?type=" + type + "&format=csv")
                            .header("Authorization", "Bearer " + ownerJwt))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("tindahanko-" + type)))
                    .andReturn();
            String csvText = csvRes.getResponse().getContentAsString(StandardCharsets.UTF_8);
            assertThat(csvText).contains(",");
        }

        // FR-031: 1-Click PDF Exports (verifies valid %PDF-1.4 binary header)
        for (String type : List.of("sales", "inventory", "receivables")) {
            MvcResult pdfRes = mockMvc.perform(get("/api/owner/analytics/export?type=" + type + "&format=pdf")
                            .header("Authorization", "Bearer " + ownerJwt))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                    .andReturn();
            byte[] pdfBytes = pdfRes.getResponse().getContentAsByteArray();
            String header = new String(pdfBytes, 0, Math.min(8, pdfBytes.length), StandardCharsets.ISO_8859_1);
            assertThat(header).startsWith("%PDF-1.4");
            assertThat(pdfBytes.length).isGreaterThan(300);
        }
    }
}
