package com.kagimbz.common_lib.enums.notification;

/**
 * Business events that can trigger a customer notification.
 * Each event maps to a notification template in the notification-service.
 */
public enum NotificationEventType {
    LOAN_CREATED,          // Loan approved and record created
    LOAN_DISBURSED,        // Funds sent to customer
    LOAN_REPAYMENT,        // Repayment received
    LOAN_OVERDUE,          // Loan has become overdue (sweep job)
    LOAN_CANCELLED,        // Loan was cancelled
    LOAN_CLOSED,           // Loan fully repaid
    LOAN_WRITTEN_OFF,      // Loan written off
    DUE_DATE_REMINDER,     // Pre-due-date reminder
    LATE_FEE_APPLIED,       // Late fee was charged
    INTEREST_APPLIED       // Interest was charged
}
