package com.kagimbz.loan_service.dto.response;

import com.kagimbz.common_lib.enums.product.FeeCalculationType;
import com.kagimbz.common_lib.enums.product.FeeType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/** Lightweight fee representation embedded inside a ProductSummary
 * response used by the product-service client.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeeSummary {
    private FeeType feeType;
    private FeeCalculationType calculationType;
    private BigDecimal amount;
    private Integer daysAfterDue;
}
