package com.tindahanko.repository;

import com.tindahanko.entity.TransactionItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface TransactionItemRepository extends JpaRepository<TransactionItem, Long> {
    boolean existsByProductProductId(Long productId);
}
