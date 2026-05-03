package com.kagimbz.common_lib.enums.product;

/**
 * Categorizes the different fees that can be applied to a loan product.
 *
 * SERVICE_FEE  – one-time origination charge (fixed or %-based).
 * DAILY_FEE    – accrues each day on the outstanding balance.
 * LATE_FEE     – triggered when a payment is N days overdue.
 */
public enum FeeType {
    SERVICE_FEE,
    DAILY_FEE,
    LATE_FEE
}
