package com.kagimbz.product_service.dto.response;

import com.kagimbz.common_lib.enums.loan.LoanStructure;
import com.kagimbz.common_lib.enums.product.TenureType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Full product representation returned on GET / POST / PUT.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductResponse {
    private Long id;
    private String name;
    private String description;
    private Integer tenureValue;
    private TenureType tenureType;
    private BigDecimal minimumAmount;
    private BigDecimal maximumAmount;
    private BigDecimal interestRate;
    private LoanStructure loanStructure;
    private Boolean consolidatedBillingEnabled;
    private Integer gracePeriodDays;
    private Boolean active;
    private List<FeeResponse> fees;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
