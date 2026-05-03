package com.kagimbz.common_lib.enums.loan;

/**
 * Represents the lifecycle states a loan installment can pass through.
 *
 * Values:
 *  PENDING        - not yet due.
 *  DUE            - past due date with outstanding amount.
 *  OVERDUE        - past due + past grace period.
 *  PARTIALLY_PAID - payment received but balance remains.
 *  PAID           - fully paid.
 */
public enum LoanInstallmentStatus {
    PENDING,
    DUE,
    OVERDUE,
    PARTIALLY_PAID,
    PAID

}
