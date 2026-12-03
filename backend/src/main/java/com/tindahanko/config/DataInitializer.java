package com.tindahanko.config;

import com.tindahanko.entity.*;
import com.tindahanko.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger logger = LoggerFactory.getLogger(DataInitializer.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final ProductRepository productRepository;
    private final CustomerRepository customerRepository;
    private final SaleTransactionRepository saleTransactionRepository;
    private final CreditLedgerEntryRepository creditLedgerEntryRepository;
    private final PaymentRepository paymentRepository;

    public DataInitializer(UserRepository userRepository,
                           PasswordEncoder passwordEncoder,
                           ProductRepository productRepository,
                           CustomerRepository customerRepository,
                           SaleTransactionRepository saleTransactionRepository,
                           CreditLedgerEntryRepository creditLedgerEntryRepository,
                           PaymentRepository paymentRepository) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.productRepository = productRepository;
        this.customerRepository = customerRepository;
        this.saleTransactionRepository = saleTransactionRepository;
        this.creditLedgerEntryRepository = creditLedgerEntryRepository;
        this.paymentRepository = paymentRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        // 1. Ensure default Store Owner exists
        User admin;
        Optional<User> adminOpt = userRepository.findByUsername("admin");
        if (adminOpt.isEmpty()) {
            admin = new User(
                    "admin",
                    passwordEncoder.encode("Password123"),
                    "John Lloyd Lourence Rabanal",
                    "09914731143",
                    "akosirabanal@gmail.com",
                    Role.STORE_OWNER
            );
            admin = userRepository.save(admin);
            logger.info("Initialized default Store Owner: admin / Password123 (Mobile: 09914731143)");
        } else {
            admin = adminOpt.get();
            if (admin.getEmail() == null || admin.getEmail().isEmpty()) {
                admin.setEmail("akosirabanal@gmail.com");
                admin = userRepository.save(admin);
            }
        }

        // 2. Ensure default Customer Ana exists
        Optional<User> anaOpt = userRepository.findByUsername("customer_ana");
        if (anaOpt.isEmpty()) {
            User ana = new User(
                    "customer_ana",
                    passwordEncoder.encode("CustPassword123"),
                    "Ana Reyes Santos",
                    "09205556677",
                    "ana.reyes@gmail.com",
                    Role.CUSTOMER
            );
            userRepository.save(ana);
            logger.info("Initialized default Customer: customer_ana / CustPassword123 (Mobile: 09205556677)");
        } else {
            User ana = anaOpt.get();
            if (ana.getEmail() == null || ana.getEmail().isEmpty()) {
                ana.setEmail("ana.reyes@gmail.com");
                userRepository.save(ana);
            }
        }

        // 3. Ensure test Customer Juan exists
        Optional<User> juanOpt = userRepository.findByUsername("customer_juan");
        if (juanOpt.isEmpty()) {
            User juan = new User(
                    "customer_juan",
                    passwordEncoder.encode("JuanPassword123"),
                    "Juan Dela Cruz",
                    "09170000000",
                    "juan.delacruz@gmail.com",
                    Role.CUSTOMER
            );
            userRepository.save(juan);
            logger.info("Initialized test Customer: customer_juan / JuanPassword123 (Mobile: 09170000000)");
        } else {
            User juan = juanOpt.get();
            if (juan.getEmail() == null || juan.getEmail().isEmpty()) {
                juan.setEmail("juan.delacruz@gmail.com");
                userRepository.save(juan);
            }
        }

        // 4. Seed realistic Sari-Sari Store Product Catalog if empty
        if (productRepository.count() == 0) {
            List<Product> initialProducts = List.of(
                    new Product(admin, "Lucky Me Pancit Canton Original", "Instant Noodles", new BigDecimal("18.00"), new BigDecimal("14.00"), 45, 10),
                    new Product(admin, "Nescafe Classic 3-in-1 Twin Pack", "Beverages", new BigDecimal("16.00"), new BigDecimal("12.50"), 60, 15),
                    new Product(admin, "Argentina Corned Beef 150g", "Canned Goods", new BigDecimal("42.00"), new BigDecimal("35.00"), 24, 8),
                    new Product(admin, "Century Tuna Flakes in Oil 155g", "Canned Goods", new BigDecimal("44.00"), new BigDecimal("37.00"), 6, 8),
                    new Product(admin, "Coca-Cola Mismo 290ml", "Beverages", new BigDecimal("22.00"), new BigDecimal("17.50"), 36, 12),
                    new Product(admin, "Bear Brand Fortified Swak 33g", "Dairy & Milk", new BigDecimal("15.00"), new BigDecimal("12.00"), 5, 10),
                    new Product(admin, "Silver Swan Soy Sauce 200ml", "Condiments", new BigDecimal("20.00"), new BigDecimal("16.00"), 18, 5),
                    new Product(admin, "Safeguard Pure White 60g", "Personal Care", new BigDecimal("32.00"), new BigDecimal("26.50"), 20, 6),
                    new Product(admin, "SkyFlakes Crackers Single Pack", "Snacks", new BigDecimal("10.00"), new BigDecimal("7.50"), 50, 12),
                    new Product(admin, "Sinandomeng Rice 1kg", "Rice & Grains", new BigDecimal("58.00"), new BigDecimal("50.00"), 30, 10)
            );
            productRepository.saveAll(initialProducts);
            logger.info("Seeded {} initial Sari-Sari Store products.", initialProducts.size());
        }

        // 5. Seed initial Customer Utang Profiles if empty (linked to customer_ana & customer_juan mobiles)
        if (customerRepository.count() == 0) {
            Customer anaProfile = customerRepository.save(new Customer(
                    "Ana Reyes Santos",
                    "09205556677",
                    "Purok 2, near basketball court",
                    new BigDecimal("2000.00"),
                    LocalDate.now().plusDays(7)
            ));
            Customer juanProfile = customerRepository.save(new Customer(
                    "Juan Dela Cruz",
                    "09170000000",
                    "Blk 4 Lot 9, Sitio Maligaya",
                    new BigDecimal("1500.00"),
                    LocalDate.now().plusDays(2)
            ));
            Customer mariaProfile = customerRepository.save(new Customer(
                    "Maria Clara Mendoza",
                    "09181234567",
                    "Corner Acacia Street, Brgy. Mabolo",
                    new BigDecimal("1000.00"),
                    LocalDate.now().minusDays(2)
            ));

            // Seed initial sample transactions & ledger history so analytics and customer portals show real DB data
            List<Product> products = productRepository.findByActiveTrueOrderByProductNameAsc();
            if (products.size() >= 4 && saleTransactionRepository.count() == 0) {
                Product p0 = products.get(0);
                Product p1 = products.get(1);
                Product p2 = products.get(2);
                Product p3 = products.get(3);

                // Sample Cash Sale
                SaleTransaction cashSale = new SaleTransaction(admin, null, SaleType.CASH, SaleStatus.COMPLETED, "Morning counter cash sale");
                cashSale.addItem(new TransactionItem(p0, 3));
                cashSale.addItem(new TransactionItem(p1, 2));
                saleTransactionRepository.save(cashSale);

                // Sample Utang Sale for Ana Reyes Santos
                SaleTransaction anaCredit = new SaleTransaction(admin, anaProfile, SaleType.CREDIT, SaleStatus.PARTIALLY_PAID, "Weekly household groceries");
                anaCredit.addItem(new TransactionItem(p2, 4));
                anaCredit.addItem(new TransactionItem(p3, 2));
                anaCredit = saleTransactionRepository.save(anaCredit);

                anaProfile.chargeUtang(anaCredit.getTotalAmount());
                anaProfile = customerRepository.save(anaProfile);
                creditLedgerEntryRepository.save(new CreditLedgerEntry(
                        anaProfile, anaCredit, null, LedgerEntryType.CHARGE,
                        anaCredit.getTotalAmount(), anaProfile.getCurrentBalance(),
                        "Utang Sale #" + anaCredit.getTransactionId() + ": Initial credit purchase"
                ));

                // Partial cash payment from Ana
                BigDecimal partialPay = new BigDecimal("50.00");
                if (anaProfile.getCurrentBalance().compareTo(partialPay) > 0) {
                    anaProfile.applyPayment(partialPay);
                    anaProfile = customerRepository.save(anaProfile);
                    Payment pay = paymentRepository.save(new Payment(
                            anaProfile, admin, PaymentMethod.CASH, partialPay, PaymentStatus.PAID, "Partial counter payment"
                    ));
                    creditLedgerEntryRepository.save(new CreditLedgerEntry(
                            anaProfile, null, pay, LedgerEntryType.PAYMENT,
                            partialPay, anaProfile.getCurrentBalance(), "CASH Repayment - Partial counter payment"
                    ));
                }

                // Sample Overdue Utang Sale for Maria Clara
                SaleTransaction mariaCredit = new SaleTransaction(admin, mariaProfile, SaleType.CREDIT, SaleStatus.UNPAID, "Pantry restock utang");
                mariaCredit.addItem(new TransactionItem(p0, 5));
                mariaCredit.addItem(new TransactionItem(p2, 3));
                mariaCredit = saleTransactionRepository.save(mariaCredit);

                mariaProfile.chargeUtang(mariaCredit.getTotalAmount());
                mariaProfile = customerRepository.save(mariaProfile);
                creditLedgerEntryRepository.save(new CreditLedgerEntry(
                        mariaProfile, mariaCredit, null, LedgerEntryType.CHARGE,
                        mariaCredit.getTotalAmount(), mariaProfile.getCurrentBalance(),
                        "Utang Sale #" + mariaCredit.getTransactionId() + ": Pantry restock utang"
                ));
            }
            logger.info("Seeded initial Customer Utang profiles (Ana, Juan, Maria) and sample transactions.");
        }
    }
}
