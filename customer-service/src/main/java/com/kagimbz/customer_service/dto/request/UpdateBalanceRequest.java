package com.kagimbz.customer_service.dto.request;

import com.kagimbz.common_lib.enums.customer.BalanceUpdateOperation;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Payload for updating a customer's balance.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateBalanceRequest {
    @NotNull
    @DecimalMin(value = "0.01", message = "Amount must be at least 0.01")
    private BigDecimal amount;

    /**
     * INCREASE -> a loan was disbursed.
     * DECREASE -> a repayment was received.
     */
    @NotNull
    private BalanceUpdateOperation operation;
}
