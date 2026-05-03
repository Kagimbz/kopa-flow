package com.kagimbz.product_service.dto.response;

import com.kagimbz.common_lib.enums.product.FeeCalculationType;
import com.kagimbz.common_lib.enums.product.FeeType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Fee representation embedded inside a ProductResponse.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeeResponse {
    private Long id;
    private FeeType feeType;
    private FeeCalculationType calculationType;
    private BigDecimal amount;
    private Integer daysAfterDue;
    private String description;
}
