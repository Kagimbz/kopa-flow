package com.kagimbz.common_lib.enums.customer;

/**
 * Operation used during balance update.
 *
 * Options:
 * INCREASE -> a loan was disbursed.
 * DECREASE -> a repayment was received.
 */
public enum BalanceUpdateOperation {
    INCREASE,
    DECREASE
}
