package com.kagimbz.loan_service.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Payload for creating or updating a loan.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateLoanRequest {

    @NotNull(message = "Customer ID is required")
    private Long customerId;

    @NotNull(message = "Product ID is required")
    private Long productId;

    @NotNull
    @DecimalMin(value = "1.00", message = "Principal must be at least 1")
    private BigDecimal principalAmount;

    /**
     * Allows customer to opt in to consolidated billing, so this loan
     * shares a due date with their other loans under the same product.
     */
    @Builder.Default
    private Boolean useConsolidatedBilling = false;

    /** Override due date for consolidated billing group. */
    private LocalDate consolidatedDueDate;
}
