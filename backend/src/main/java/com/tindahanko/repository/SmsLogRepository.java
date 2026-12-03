package com.tindahanko.repository;

import com.tindahanko.entity.SmsDeliveryStatus;
import com.tindahanko.entity.SmsLog;
import com.tindahanko.entity.SmsMessageType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SmsLogRepository extends JpaRepository<SmsLog, Long> {
    List<SmsLog> findAllByOrderBySentAtDescSmsIdDesc();
    List<SmsLog> findByMessageTypeOrderBySentAtDescSmsIdDesc(SmsMessageType messageType);
    List<SmsLog> findByDeliveryStatusOrderBySentAtDescSmsIdDesc(SmsDeliveryStatus deliveryStatus);
    boolean existsByProductProductId(Long productId);
    boolean existsByCustomerCustomerId(Long customerId);
}
