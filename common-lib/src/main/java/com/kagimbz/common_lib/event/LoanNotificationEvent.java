package com.kagimbz.common_lib.event;

import com.kagimbz.common_lib.enums.notification.NotificationEventType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * Event published whenever something notable happens to a loan.
 *
 * The notification-service listens for these events and dispatches
 * messages to customers through their preferred channels.
 *
 * {@code templateVariables} is an open map so that each event type can
 * carry its own contextual data without needing a separate event class.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoanNotificationEvent {

    private Long loanId;
    private Long customerId;
    private String customerEmail;
    private String customerPhone;
    private NotificationEventType eventType;

    /** Monetary amount relevant to the event (disbursement, repayment, etc.). */
    private BigDecimal amount;

    /** The due date relevant to the event (for reminders / overdue notices). */
    private LocalDate dueDate;

    /** Key-value pairs injected into notification templates. */
    private Map<String, String> templateVariables;

    /** When the event was raised — for audit and ordering. */
    @Builder.Default
    private LocalDateTime occurredAt = LocalDateTime.now();
}
