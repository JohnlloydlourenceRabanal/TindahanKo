package com.tindahanko.repository;

import com.tindahanko.entity.SaleStatus;
import com.tindahanko.entity.SaleTransaction;
import com.tindahanko.entity.SaleType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface SaleTransactionRepository extends JpaRepository<SaleTransaction, Long> {
    List<SaleTransaction> findAllByOrderByCreatedAtDesc();
    List<SaleTransaction> findByCustomerCustomerIdOrderByCreatedAtDesc(Long customerId);
    List<SaleTransaction> findByCustomerCustomerIdAndSaleTypeOrderByCreatedAtDesc(Long customerId, SaleType saleType);
    List<SaleTransaction> findByCustomerCustomerIdAndSaleTypeAndStatusInOrderByCreatedAtAsc(
            Long customerId, SaleType saleType, List<SaleStatus> statuses);
    boolean existsByCustomerCustomerId(Long customerId);
    List<SaleTransaction> findByCreatedAtBetweenOrderByCreatedAtDesc(LocalDateTime start, LocalDateTime end);

    @Query("SELECT DISTINCT t FROM SaleTransaction t LEFT JOIN FETCH t.items LEFT JOIN FETCH t.customer ORDER BY t.createdAt DESC")
    List<SaleTransaction> findAllWithItemsAndCustomerOrderByCreatedAtDesc();

    @Query("SELECT DISTINCT t FROM SaleTransaction t LEFT JOIN FETCH t.items WHERE t.customer.customerId = :customerId AND t.saleType = :saleType ORDER BY t.createdAt DESC")
    List<SaleTransaction> findByCustomerWithItems(@Param("customerId") Long customerId, @Param("saleType") SaleType saleType);
}
