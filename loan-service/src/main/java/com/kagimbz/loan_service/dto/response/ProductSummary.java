package com.kagimbz.loan_service.dto.response;

import com.kagimbz.common_lib.enums.loan.LoanStructure;
import com.kagimbz.common_lib.enums.product.TenureType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/** Lightweight response used by the product-service client. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductSummary {
    private Long id;
    private BigDecimal interestRate;
    private Integer tenureValue;
    private TenureType tenureType;
    private LoanStructure loanStructure;
    private BigDecimal minimumAmount;
    private BigDecimal maximumAmount;
    private Boolean consolidatedBillingEnabled;
    private Integer gracePeriodDays;
    private List<FeeSummary> fees;
}
