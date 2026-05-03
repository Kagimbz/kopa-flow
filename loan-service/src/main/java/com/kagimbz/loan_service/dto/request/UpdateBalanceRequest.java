package com.kagimbz.loan_service.dto.request;

import com.kagimbz.common_lib.enums.customer.BalanceUpdateOperation;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

/**
 * Payload for updating a customer's balance.
 *
 */
public record UpdateBalanceRequest(
        @NotNull
        @DecimalMin(value = "0.01", message = "Amount must be at least 0.01")
        BigDecimal amount,
        @NotNull
        BalanceUpdateOperation operation
) { }
