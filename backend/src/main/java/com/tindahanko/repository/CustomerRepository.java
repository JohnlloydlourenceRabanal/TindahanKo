package com.tindahanko.repository;

import com.tindahanko.entity.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface CustomerRepository extends JpaRepository<Customer, Long> {
    Optional<Customer> findByMobileNumber(String mobileNumber);
    boolean existsByMobileNumber(String mobileNumber);
    boolean existsByMobileNumberAndCustomerIdNot(String mobileNumber, Long customerId);
    List<Customer> findAllByOrderByFullNameAsc();
    List<Customer> findByCurrentBalanceGreaterThanOrderByCurrentBalanceDesc(BigDecimal amount);
}
