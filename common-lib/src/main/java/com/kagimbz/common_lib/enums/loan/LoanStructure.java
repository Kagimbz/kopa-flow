package com.kagimbz.common_lib.enums.loan;

/**
 * Determines how the loan principal is repaid.
 *
 * LUMP_SUM     – single repayment of principal + fees at maturity.
 * INSTALLMENT  – principal split into equal periodic payments (billing cycles).
 */
public enum LoanStructure {
    LUMP_SUM,
    INSTALLMENT
}
