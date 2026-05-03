package com.kagimbz.loan_service.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Payload for creating a repayment request.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RepaymentRequest {

    @NotNull
    @DecimalMin(value = "0.01", message = "Repayment amount must be positive")
    private BigDecimal amount;

    /** Payment reference (e.g. M-Pesa receipt, bank reference). */
    private String reference;
}
