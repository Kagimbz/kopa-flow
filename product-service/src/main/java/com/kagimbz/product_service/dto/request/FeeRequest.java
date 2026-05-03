package com.kagimbz.product_service.dto.request;

import com.kagimbz.common_lib.enums.product.FeeCalculationType;
import com.kagimbz.common_lib.enums.product.FeeType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Fee definition embedded inside a product create/update request.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeeRequest {

    @NotNull
    private FeeType feeType;

    @NotNull
    private FeeCalculationType calculationType;

    @NotNull
    @DecimalMin(value = "0.0")
    private BigDecimal amount;

    /**
     * Only relevant when feeType == LATE_FEE; defaults to 0.
     */
    @Builder.Default
    @Min(0)
    private Integer daysAfterDue = 0;

    private String description;
}
