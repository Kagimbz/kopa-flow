package com.kagimbz.notification_service.model;

import com.kagimbz.common_lib.enums.notification.NotificationChannel;
import com.kagimbz.common_lib.enums.notification.NotificationEventType;
import com.kagimbz.common_lib.enums.notification.NotificationLogStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * Immutable audit record of every notification dispatched (or attempted).
 */
@Entity
@Table(
        name = "notification_logs",
        indexes = {
                @Index(name = "idx_log_loan_date", columnList = "loan_id, sent_at"),
                @Index(name = "idx_log_customer_date", columnList = "customer_id, sent_at")
        }
)
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column
    private Long loanId;

    @Column
    private Long customerId;

    /** Matches a value from {@link NotificationEventType}. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NotificationEventType eventType;

    /** Matches a value from {@link NotificationChannel}. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NotificationChannel channel;

    /** Email address or phone number. */
    @Column
    private String recipient;

    @Column(columnDefinition = "TEXT")
    private String messageBody;

    /** Matches a value from {@link NotificationLogStatus}.
     * For FAILED notifications, {@code errorMessage} holds the reason.
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NotificationLogStatus status;

    @Column(length = 1000)
    private String errorMessage;

    @CreationTimestamp
    @Column(updatable = false, nullable = false)
    private LocalDateTime sentAt;
}
