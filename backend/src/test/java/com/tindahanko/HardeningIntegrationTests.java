package com.tindahanko;

import com.tindahanko.dto.*;
import com.tindahanko.entity.Customer;
import com.tindahanko.entity.SmsDeliveryStatus;
import com.tindahanko.entity.User;
import com.tindahanko.repository.CustomerRepository;
import com.tindahanko.repository.ProductRepository;
import com.tindahanko.repository.SmsLogRepository;
import com.tindahanko.repository.UserRepository;
import com.tindahanko.service.EmailService;
import com.tindahanko.service.SemaphoreService;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.net.SocketTimeoutException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("local")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:tindahanko_hardening_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "semaphore.api.key=",
        "resend.api.key="
})
class HardeningIntegrationTests {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private SmsLogRepository smsLogRepository;

    @Autowired
    private SemaphoreService semaphoreService;

    @Autowired
    private EmailService emailService;

    @Autowired
    private RestTemplate externalApiRestTemplate;

    private MockMvc mockMvc;
    private String ownerJwt;
    private String anaJwt;
    private String juanJwt;

    @BeforeEach
    void setUp() throws Exception {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        ownerJwt = loginAndExtractToken("admin", "Password123");
        anaJwt = loginAndExtractToken("customer_ana", "CustPassword123");
        juanJwt = loginAndExtractToken("customer_juan", "JuanPassword123");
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
    @Order(1)
    void test01_ValidRequest_CreateProductRecordCreditSaleAndCashPayment() throws Exception {
        ProductRequest prodReq = new ProductRequest();
        prodReq.setProductName("Century Tuna Flakes 155g Hardening");
        prodReq.setCategory("Canned Goods");
        prodReq.setCostPrice(new BigDecimal("28.00"));
        prodReq.setUnitPrice(new BigDecimal("35.00"));
        prodReq.setStockQty(15);
        prodReq.setReorderThreshold(4);

        MvcResult pRes = mockMvc.perform(post("/api/owner/products")
                        .header("Authorization", "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(prodReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.productName").value("Century Tuna Flakes 155g Hardening"))
                .andReturn();
        Long productId = objectMapper.readTree(pRes.getResponse().getContentAsString()).get("productId").asLong();

        CustomerRequest custReq = new CustomerRequest();
        custReq.setFullName("Aling Nena Valid Test");
        custReq.setMobileNumber("09171239876");
        custReq.setAddressNote("Block 2 Lot 8");
        custReq.setCreditLimit(new BigDecimal("500.00"));
        custReq.setDueDate(LocalDate.now().plusDays(7));

        MvcResult cRes = mockMvc.perform(post("/api/owner/customers")
                        .header("Authorization", "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(custReq)))
                .andExpect(status().isCreated())
                .andReturn();
        Long customerId = objectMapper.readTree(cRes.getResponse().getContentAsString()).get("customerId").asLong();

        CreateSaleRequest saleReq = new CreateSaleRequest();
        saleReq.setSaleType("CREDIT");
        saleReq.setCustomerId(customerId);
        saleReq.setItems(List.of(new SaleItemRequest(productId, 2)));

        mockMvc.perform(post("/api/owner/sales")
                        .header("Authorization", "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(saleReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalAmount").value(70.00))
                .andExpect(jsonPath("$.customerUpdatedBalance").value(70.00));

        assertThat(productRepository.findById(productId).orElseThrow().getStockQty()).isEqualTo(13);
    }

    @Test
    @Order(2)
    void test02_InvalidRequest_DtoBeanValidationReturns400WithFieldErrors() throws Exception {
        // Blank product name, negative cost price, negative stock -> 400 Validation Error
        ProductRequest invalidProd = new ProductRequest();
        invalidProd.setProductName("");
        invalidProd.setCategory("");
        invalidProd.setUnitPrice(new BigDecimal("0.00"));
        invalidProd.setCostPrice(new BigDecimal("-5.00"));
        invalidProd.setStockQty(-1);
        invalidProd.setReorderThreshold(-2);

        MvcResult res = mockMvc.perform(post("/api/owner/products")
                        .header("Authorization", "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidProd)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Validation Error"))
                .andExpect(jsonPath("$.fieldErrors.productName").exists())
                .andExpect(jsonPath("$.fieldErrors.unitPrice").exists())
                .andExpect(jsonPath("$.fieldErrors.stockQty").exists())
                .andReturn();

        String body = res.getResponse().getContentAsString();
        assertThat(body).doesNotContain("java.lang.", "at com.tindahanko");
    }

    @Test
    @Order(3)
    void test03_InvalidRequest_MalformedJsonAndMissingParamReturn400() throws Exception {
        // Malformed JSON body -> 400 Bad Request without stack trace
        MvcResult badJson = mockMvc.perform(post("/api/owner/products")
                        .header("Authorization", "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"productName\": \"Broken JSON\", \"unitPrice\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andReturn();
        assertThat(badJson.getResponse().getContentAsString()).doesNotContain("at org.springframework");

        // Missing required mobileNumber query parameter on portal -> 400 Bad Request
        mockMvc.perform(get("/api/portal/balance"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(Matchers.containsString("mobileNumber")));
    }

    @Test
    @Order(4)
    void test04_BusinessRuleViolation_CreditLimitOverflowAndNegativeStockReturn400WithAcidRollback() throws Exception {
        ProductRequest prodReq = new ProductRequest();
        prodReq.setProductName("Silver Swan Soy Sauce 200ml Hardening");
        prodReq.setCategory("Condiments");
        prodReq.setCostPrice(new BigDecimal("12.00"));
        prodReq.setUnitPrice(new BigDecimal("20.00"));
        prodReq.setStockQty(5);
        prodReq.setReorderThreshold(2);

        Long productId = objectMapper.readTree(mockMvc.perform(post("/api/owner/products")
                        .header("Authorization", "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(prodReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString()).get("productId").asLong();

        CustomerRequest custReq = new CustomerRequest();
        custReq.setFullName("Pedro Limit Test");
        custReq.setMobileNumber("09182223344");
        custReq.setCreditLimit(new BigDecimal("50.00"));

        Long customerId = objectMapper.readTree(mockMvc.perform(post("/api/owner/customers")
                        .header("Authorization", "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(custReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString()).get("customerId").asLong();

        // Attempt credit purchase of 3 x 20.00 = 60.00 > 50.00 credit limit -> 400 + ACID rollback
        CreateSaleRequest overLimit = new CreateSaleRequest();
        overLimit.setSaleType("CREDIT");
        overLimit.setCustomerId(customerId);
        overLimit.setItems(List.of(new SaleItemRequest(productId, 3)));

        mockMvc.perform(post("/api/owner/sales")
                        .header("Authorization", "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(overLimit)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(Matchers.containsString("Credit limit exceeded")));

        assertThat(productRepository.findById(productId).orElseThrow().getStockQty()).isEqualTo(5);
        assertThat(customerRepository.findById(customerId).orElseThrow().getCurrentBalance()).isEqualByComparingTo("0.00");

        // Attempt stock deduction below zero (-10 when 5 available) -> 400
        StockAdjustmentRequest negAdjust = new StockAdjustmentRequest();
        negAdjust.setDelta(-10);
        mockMvc.perform(patch("/api/owner/products/" + productId + "/stock")
                        .header("Authorization", "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(negAdjust)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @Order(5)
    void test05_UnauthenticatedRequest_ProtectedCoreEndpointsReturn401() throws Exception {
        // Missing Authorization header -> 401
        mockMvc.perform(get("/api/owner/products")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/owner/sales").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/customer/portal")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/user/profile")).andExpect(status().isUnauthorized());

        // Tampered / invalid Bearer token -> 401
        mockMvc.perform(get("/api/owner/products")
                        .header("Authorization", "Bearer invalid.tampered.jwt.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @Order(6)
    void test06_RoleBasedAccessControl_CustomerBlockedFromOwnerEndpointsWith403() throws Exception {
        mockMvc.perform(get("/api/owner/products")
                        .header("Authorization", "Bearer " + anaJwt))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(post("/api/owner/products")
                        .header("Authorization", "Bearer " + anaJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/owner/sales")
                        .header("Authorization", "Bearer " + anaJwt))
                .andExpect(status().isForbidden());
    }

    @Test
    @Order(7)
    void test07_CrossUserRecordAccess_UserCannotAccessOrModifyAnotherUsersProfile_Returns403() throws Exception {
        User ana = userRepository.findByUsername("customer_ana").orElseThrow();
        User juan = userRepository.findByUsername("customer_juan").orElseThrow();

        // Ana can access her own profile by ID
        mockMvc.perform(get("/api/user/" + ana.getUserId() + "/profile")
                        .header("Authorization", "Bearer " + anaJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("customer_ana"));

        // Ana CANNOT view Juan's profile by changing userId in URL -> 403 Forbidden (IDOR blocked)
        mockMvc.perform(get("/api/user/" + juan.getUserId() + "/profile")
                        .header("Authorization", "Bearer " + anaJwt))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        // Ana CANNOT update Juan's profile by changing userId in URL -> 403 Forbidden
        ProfileUpdateRequest hijackUpdate = new ProfileUpdateRequest("Hijacked Name", "09170000000", "hijack@gmail.com");
        mockMvc.perform(put("/api/user/" + juan.getUserId() + "/profile")
                        .header("Authorization", "Bearer " + anaJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(hijackUpdate)))
                .andExpect(status().isForbidden());
    }

    @Test
    @Order(8)
    void test08_CrossUserRecordAccess_CustomerCannotAccessAnotherCustomersLedger_Returns403And404() throws Exception {
        Customer anaLedger = customerRepository.findByMobileNumber("09205556677").orElseThrow();
        Customer otherCustomer = customerRepository.findAll().stream()
                .filter(c -> !c.getCustomerId().equals(anaLedger.getCustomerId()))
                .findFirst()
                .orElseThrow();

        // Ana can view her own linked customer ledger by ID -> 200 OK
        mockMvc.perform(get("/api/customer/portal/" + anaLedger.getCustomerId())
                        .header("Authorization", "Bearer " + anaJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customer.mobileNumber").value("09205556677"));

        // Ana CANNOT access another customer's ledger by changing customerId in URL -> 403 Forbidden
        mockMvc.perform(get("/api/customer/portal/" + otherCustomer.getCustomerId())
                        .header("Authorization", "Bearer " + anaJwt))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        // Non-existent customerId -> 404 Not Found
        mockMvc.perform(get("/api/customer/portal/999999")
                        .header("Authorization", "Bearer " + anaJwt))
                .andExpect(status().isNotFound());
    }

    @Test
    @Order(9)
    void test09_ConflictAndNotFound_DuplicateRecordsReturn409AndMissingRecordsReturn404() throws Exception {
        // Non-existent product, customer, and sale -> 404 Not Found
        mockMvc.perform(get("/api/owner/products/999999")
                        .header("Authorization", "Bearer " + ownerJwt))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(get("/api/owner/customers/999999")
                        .header("Authorization", "Bearer " + ownerJwt))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/owner/sales/999999")
                        .header("Authorization", "Bearer " + ownerJwt))
                .andExpect(status().isNotFound());

        // Unknown valid 11-digit mobile on portal -> 404 Not Found
        mockMvc.perform(get("/api/portal/balance?mobileNumber=09998887777"))
                .andExpect(status().isNotFound());

        // Duplicate customer mobile -> 409 Conflict
        CustomerRequest dupCust = new CustomerRequest();
        dupCust.setFullName("Duplicate Ana");
        dupCust.setMobileNumber("09205556677");
        dupCust.setCreditLimit(new BigDecimal("500.00"));

        mockMvc.perform(post("/api/owner/customers")
                        .header("Authorization", "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dupCust)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @Order(10)
    void test10_PaginationAndDtoSecurity_ListEndpointsPaginateAndNeverExposePasswordHashOrStackTraces() throws Exception {
        // Paginated products (page=0, size=2)
        MvcResult prodPage = mockMvc.perform(get("/api/owner/products?page=0&size=2")
                        .header("Authorization", "Bearer " + ownerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").isNumber())
                .andExpect(jsonPath("$.totalPages").isNumber())
                .andExpect(jsonPath("$.products.length()").value(Matchers.lessThanOrEqualTo(2)))
                .andReturn();

        // Paginated customers, sales, and SMS logs
        mockMvc.perform(get("/api/owner/customers?page=0&size=2")
                        .header("Authorization", "Bearer " + ownerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.customers.length()").value(Matchers.lessThanOrEqualTo(2)));

        mockMvc.perform(get("/api/owner/sales?page=0&size=2")
                        .header("Authorization", "Bearer " + ownerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.sales").isArray());

        mockMvc.perform(get("/api/owner/sms/logs?page=0&size=2")
                        .header("Authorization", "Bearer " + ownerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.logs").isArray());

        // DTO check: profile & auth endpoints never expose passwordHash
        MvcResult meRes = mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + ownerJwt))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(meRes.getResponse().getContentAsString())
                .doesNotContain("passwordHash", "password_hash", "$2a$10$");
        assertThat(prodPage.getResponse().getContentAsString())
                .doesNotContain("passwordHash", "password_hash");
    }

    @Test
    @Order(11)
    void test11_ExternalSystemFailure_SemaphoreSmsTimeoutDoesNotCrashPosSaleOrReminder() throws Exception {
        // Simulate Semaphore SMS API timeout / network outage using a mock RestTemplate
        RestTemplate failingRest = mock(RestTemplate.class);
        when(failingRest.postForEntity(anyString(), any(), eq(String.class)))
                .thenThrow(new ResourceAccessException("Read timed out", new SocketTimeoutException("Read timed out")));

        try {
            semaphoreService.setApiKey("live_test_semaphore_key_for_failure_simulation");
            semaphoreService.setRestTemplate(failingRest);

            Customer ana = customerRepository.findByMobileNumber("09205556677").orElseThrow();
            Long productId = productRepository.findByActiveTrueOrderByProductNameAsc().get(0).getProductId();

            // Record a Credit (Utang) sale while Semaphore SMS API is timing out -> MUST succeed (201 Created) with fallback notice!
            CreateSaleRequest saleReq = new CreateSaleRequest();
            saleReq.setSaleType("CREDIT");
            saleReq.setCustomerId(ana.getCustomerId());
            saleReq.setItems(List.of(new SaleItemRequest(productId, 1)));

            mockMvc.perform(post("/api/owner/sales")
                            .header("Authorization", "Bearer " + ownerJwt)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(saleReq)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.alertsTriggered[0]").value(Matchers.containsString("SMS gateway temporarily unavailable")));

            // Manual SMS reminder while Semaphore is down -> MUST return 200 OK with FAILED audit status (no 500 crash)
            mockMvc.perform(post("/api/owner/customers/" + ana.getCustomerId() + "/remind")
                            .header("Authorization", "Bearer " + ownerJwt))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.deliveryStatus").value(SmsDeliveryStatus.FAILED.name()))
                    .andExpect(jsonPath("$.providerResponse").value(Matchers.containsString("Read timed out")));
        } finally {
            semaphoreService.setApiKey("");
            semaphoreService.setRestTemplate(externalApiRestTemplate);
        }
    }

    @Test
    @Order(12)
    void test12_ExternalSystemFailure_EmailGatewayDownFallsBackGracefullyOnPasswordFlows() throws Exception {
        // Simulate both Gmail SMTP and Resend REST API failing with connection/read timeout
        JavaMailSender failingMailSender = mock(JavaMailSender.class);
        when(failingMailSender.createMimeMessage()).thenThrow(new MailSendException("SMTP connection timed out"));

        RestTemplate failingRest = mock(RestTemplate.class);
        when(failingRest.postForEntity(anyString(), any(), eq(String.class)))
                .thenThrow(new ResourceAccessException("Connect timed out"));

        try {
            emailService.setMailSender(failingMailSender);
            emailService.setResendApiKey("re_live_test_failing_key");
            emailService.setRestTemplate(failingRest);

            ForgotPasswordRequest forgotReq = new ForgotPasswordRequest(
                    "admin",
                    null,
                    "akosirabanal@gmail.com",
                    "John Lloyd Lourence Rabanal",
                    "email"
            );

            // Forgot Password MUST NOT crash when external email providers fail -> 200 OK with liveEmailSent=false fallback
            mockMvc.perform(post("/api/auth/forgot-password")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(forgotReq)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.liveEmailSent").value(false));
        } finally {
            emailService.setResendApiKey("");
            emailService.setRestTemplate(externalApiRestTemplate);
        }
    }
}
