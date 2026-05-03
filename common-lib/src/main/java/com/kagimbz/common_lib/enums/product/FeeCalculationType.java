package com.kagimbz.common_lib.enums.product;

/**
 * Determines how a fee amount is computed.
 *
 * FIXED      – a flat monetary amount regardless of loan size.
 * PERCENTAGE – a percentage of the loan principal or outstanding balance.
 */
public enum FeeCalculationType {
    FIXED,
    PERCENTAGE
}
