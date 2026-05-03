package com.kagimbz.common_lib.enums.loan;

/**
 * Represents the lifecycle states a loan can pass through.
 *
 * State transitions:
 *   PENDING -> CANCELLED (before disbursement)
 *   PENDING -> ACTIVE (after disbursement)
 *   ACTIVE  -> CANCELLED (within grace period)
 *   ACTIVE  -> OVERDUE (sweep job; missed payment)
 *   ACTIVE  -> CLOSED  (fully repaid)
 *   OVERDUE -> CLOSED  (late repayment received)
 *   OVERDUE -> WRITTEN_OFF (sweep job; uncollectable)
 */
public enum LoanStatus {
    PENDING,      // Loan approved, not yet disbursed
    ACTIVE,       // Disbursed and in good standing
    OVERDUE,      // One or more installments past due
    CLOSED,       // Fully repaid
    CANCELLED,    // Cancelled before/during grace period
    WRITTEN_OFF   // Deemed uncollectable
}
