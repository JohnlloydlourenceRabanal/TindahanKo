package com.tindahanko.repository;

import com.tindahanko.entity.Payment;
import com.tindahanko.entity.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {
    List<Payment> findByCustomerCustomerIdOrderByPaidAtDesc(Long customerId);
    List<Payment> findByPaymentStatusOrderByPaidAtDesc(PaymentStatus status);
    boolean existsByCustomerCustomerId(Long customerId);
}
