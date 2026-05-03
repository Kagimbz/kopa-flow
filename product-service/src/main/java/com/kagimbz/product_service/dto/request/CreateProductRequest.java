package com.kagimbz.product_service.dto.request;

import com.kagimbz.common_lib.enums.loan.LoanStructure;
import com.kagimbz.common_lib.enums.product.TenureType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * Payload for creating or updating a loan product.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateProductRequest {

    @NotBlank(message = "Product name is required")
    @Size(max = 100)
    private String name;

    @Size(max = 1000)
    private String description;


    // Tenure

    @NotNull
    @Positive(message = "Tenure must be a positive integer")
    private Integer tenureValue;

    @NotNull
    private TenureType tenureType;


    // Amounts

    @NotNull
    @DecimalMin(value = "1.00", message = "Minimum amount must be at least 1")
    private BigDecimal minimumAmount;

    @NotNull
    @DecimalMin(value = "1.00", message = "Maximum amount must be at least 1")
    private BigDecimal maximumAmount;

    @NotNull
    @DecimalMin(value = "0.0")
    @DecimalMax(value = "1.0", message = "Interest rate must be between 0 and 1 (e.g. 0.24 for 24%)")
    private BigDecimal interestRate;


    // Structure

    @NotNull
    private LoanStructure loanStructure;

    @Builder.Default
    private Boolean consolidatedBillingEnabled = false;

    @Builder.Default
    @Min(0)
    private Integer gracePeriodDays = 0;


    // Fees

    @Valid
    private List<FeeRequest> fees;
}
