package com.tindahanko.repository;

import com.tindahanko.entity.CreditLedgerEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CreditLedgerEntryRepository extends JpaRepository<CreditLedgerEntry, Long> {
    List<CreditLedgerEntry> findByCustomerCustomerIdOrderByCreatedAtDescLedgerIdDesc(Long customerId);
    boolean existsByCustomerCustomerId(Long customerId);
}
