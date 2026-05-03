package com.kagimbz.common_lib.enums.loan;

/**
 * Represents the loan transaction type.
 *
 * Available types:
 *  DISBURSEMENT  - principal sent to customer.
 *  REPAYMENT     - payment received from customer.
 *  FEE_APPLIED   - service / daily / late fee charged.
 *  FEE_WAIVED    - fee reversal (manual adjustment).
 *  WRITE_OFF     - outstanding balance written off.
 */
public enum LoanTransactionType {
    DISBURSEMENT,
    REPAYMENT,
    FEE_APPLIED,
    INTEREST_APPLIED,
    FEE_WAIVED,
    WRITE_OFF
}
