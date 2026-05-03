package com.kagimbz.customer_service.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Payload for updating a customer's loan limit.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateLoanLimitRequest {
    @NotNull
    @DecimalMin(value = "0.0", message = "Loan limit cannot be negative")
    private BigDecimal loanLimit;

    /**
     * Optional reason for audit trail.
     */
    private String reason;
}
