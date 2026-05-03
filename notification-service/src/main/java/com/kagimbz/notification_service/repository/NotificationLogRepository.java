package com.kagimbz.notification_service.repository;

import com.kagimbz.notification_service.model.NotificationLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/** Spring Data JPA repository for NotificationLog. */
@Repository
public interface NotificationLogRepository extends JpaRepository<NotificationLog, Long> {
    /** Find all notification logs for the provided loan, ordered by time sent. */
    List<NotificationLog> findByLoanIdOrderBySentAtDesc(Long loanId);

    /** Find all notification logs for the provided customer, ordered by time sent. */
    List<NotificationLog> findByCustomerIdOrderBySentAtDesc(Long customerId);
}
