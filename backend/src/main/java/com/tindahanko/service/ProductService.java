package com.tindahanko.service;

import com.tindahanko.dto.ProductRequest;
import com.tindahanko.dto.ProductResponse;
import com.tindahanko.dto.StockAdjustmentRequest;
import com.tindahanko.entity.Product;
import com.tindahanko.entity.SmsLog;
import com.tindahanko.entity.User;
import com.tindahanko.exception.ResourceConflictException;
import com.tindahanko.exception.ResourceNotFoundException;
import com.tindahanko.repository.ProductRepository;
import com.tindahanko.repository.SmsLogRepository;
import com.tindahanko.repository.TransactionItemRepository;
import com.tindahanko.repository.UserRepository;
import com.tindahanko.util.PaginationUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final TransactionItemRepository transactionItemRepository;
    private final SmsLogRepository smsLogRepository;
    private final UserRepository userRepository;
    private final SmsNotificationService smsNotificationService;

    public ProductService(ProductRepository productRepository,
                          TransactionItemRepository transactionItemRepository,
                          SmsLogRepository smsLogRepository,
                          UserRepository userRepository,
                          SmsNotificationService smsNotificationService) {
        this.productRepository = productRepository;
        this.transactionItemRepository = transactionItemRepository;
        this.smsLogRepository = smsLogRepository;
        this.userRepository = userRepository;
        this.smsNotificationService = smsNotificationService;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> listProducts(String search, String category, String stockStatus) {
        return listProducts(search, category, stockStatus, 0, 50);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> listProducts(String search, String category, String stockStatus, int page, int size) {
        List<Product> allActive = productRepository.findByActiveTrueOrderByProductNameAsc();
        List<String> categories = productRepository.findDistinctActiveCategories();

        String cleanSearch = search != null ? search.trim().toLowerCase() : "";
        String cleanCategory = category != null ? category.trim() : "";
        String cleanStatus = stockStatus != null ? stockStatus.trim().toUpperCase() : "";

        List<ProductResponse> filtered = allActive.stream()
                .filter(p -> cleanSearch.isEmpty()
                        || p.getProductName().toLowerCase().contains(cleanSearch)
                        || p.getCategory().toLowerCase().contains(cleanSearch))
                .filter(p -> cleanCategory.isEmpty() || "ALL".equalsIgnoreCase(cleanCategory)
                        || p.getCategory().equalsIgnoreCase(cleanCategory))
                .filter(p -> cleanStatus.isEmpty() || "ALL".equalsIgnoreCase(cleanStatus)
                        || p.getStockStatus().equalsIgnoreCase(cleanStatus))
                .map(ProductResponse::fromEntity)
                .toList();

        long inStockCount = allActive.stream().filter(p -> "IN_STOCK".equals(p.getStockStatus())).count();
        long lowStockCount = allActive.stream().filter(p -> "LOW_STOCK".equals(p.getStockStatus())).count();
        long outOfStockCount = allActive.stream().filter(p -> "OUT_OF_STOCK".equals(p.getStockStatus())).count();

        BigDecimal totalCostVal = allActive.stream()
                .map(p -> p.getCostPrice().multiply(BigDecimal.valueOf(p.getStockQty())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalRetailVal = allActive.stream()
                .map(p -> p.getUnitPrice().multiply(BigDecimal.valueOf(p.getStockQty())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, Object> result = new HashMap<>();
        List<ProductResponse> pagedProducts = PaginationUtils.paginate(filtered, page, size, result);
        result.put("products", pagedProducts);
        result.put("categories", categories);
        result.put("summary", Map.of(
                "totalProducts", allActive.size(),
                "inStockCount", inStockCount,
                "lowStockCount", lowStockCount,
                "outOfStockCount", outOfStockCount,
                "totalCostValuation", totalCostVal,
                "totalRetailValuation", totalRetailVal
        ));
        return result;
    }

    @Transactional(readOnly = true)
    public ProductResponse getProductById(Long productId) {
        Product product = findActiveProduct(productId);
        return ProductResponse.fromEntity(product);
    }

    @Transactional
    public ProductResponse createProduct(Long ownerUserId, ProductRequest request) {
        String cleanName = request.getProductName().trim();
        String cleanCategory = request.getCategory().trim();

        if (productRepository.existsByProductNameIgnoreCaseAndActiveTrue(cleanName)) {
            throw new ResourceConflictException("A product named '" + cleanName + "' already exists in the catalog.");
        }

        User owner = userRepository.findById(ownerUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Store Owner account not found."));

        Product product = new Product(
                owner,
                cleanName,
                cleanCategory,
                request.getUnitPrice(),
                request.getCostPrice(),
                request.getStockQty(),
                request.getReorderThreshold()
        );

        Product saved = productRepository.save(product);

        if (saved.isLowStock()) {
            smsNotificationService.sendLowStockAlert(saved);
        }

        return ProductResponse.fromEntity(saved);
    }

    @Transactional
    public ProductResponse updateProduct(Long productId, ProductRequest request) {
        Product product = findActiveProduct(productId);
        String cleanName = request.getProductName().trim();
        String cleanCategory = request.getCategory().trim();

        if (productRepository.existsByProductNameIgnoreCaseAndActiveTrueAndProductIdNot(cleanName, productId)) {
            throw new ResourceConflictException("Another product named '" + cleanName + "' already exists.");
        }

        boolean wasLowStock = product.isLowStock();
        product.setProductName(cleanName);
        product.setCategory(cleanCategory);
        product.setUnitPrice(request.getUnitPrice());
        product.setCostPrice(request.getCostPrice());
        product.setStockQty(request.getStockQty());
        product.setReorderThreshold(request.getReorderThreshold());

        Product saved = productRepository.save(product);

        if (!wasLowStock && saved.isLowStock()) {
            smsNotificationService.sendLowStockAlert(saved);
        }

        return ProductResponse.fromEntity(saved);
    }

    @Transactional
    public Map<String, Object> adjustStock(Long productId, StockAdjustmentRequest request) {
        if (request.getDelta() == 0) {
            throw new IllegalArgumentException("Stock adjustment delta cannot be zero.");
        }

        Product product = findActiveProduct(productId);
        int previousQty = product.getStockQty();
        product.adjustStock(request.getDelta());
        Product saved = productRepository.save(product);

        String smsAlertNote = null;
        if (request.getDelta() < 0 && saved.isLowStock()) {
            SmsLog log = smsNotificationService.sendLowStockAlert(saved);
            smsAlertNote = "Low stock SMS alert (" + log.getDeliveryStatus().name() + ") dispatched to Store Owner.";
        }

        Map<String, Object> res = new HashMap<>();
        res.put("product", ProductResponse.fromEntity(saved));
        res.put("previousStockQty", previousQty);
        res.put("newStockQty", saved.getStockQty());
        res.put("delta", request.getDelta());
        res.put("reason", request.getReason() != null ? request.getReason().trim() : "");
        if (smsAlertNote != null) {
            res.put("alert", smsAlertNote);
        }
        return res;
    }

    @Transactional
    public Map<String, Object> deleteProduct(Long productId) {
        Product product = findActiveProduct(productId);
        boolean referenced = transactionItemRepository.existsByProductProductId(productId)
                || smsLogRepository.existsByProductProductId(productId);

        if (referenced) {
            product.setActive(false);
            productRepository.save(product);
            return Map.of(
                    "success", true,
                    "archived", true,
                    "message", "Product '" + product.getProductName() + "' has existing sales or alert history and was safely archived from the active catalog."
            );
        } else {
            productRepository.delete(product);
            return Map.of(
                    "success", true,
                    "archived", false,
                    "message", "Product '" + product.getProductName() + "' was permanently deleted from the catalog."
            );
        }
    }

    private Product findActiveProduct(Long productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with ID: " + productId));
        if (!Boolean.TRUE.equals(product.getActive())) {
            throw new ResourceNotFoundException("Product is archived and no longer active in the catalog.");
        }
        return product;
    }
}
