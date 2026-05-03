package com.kagimbz.loan_service.dto.response;

import com.kagimbz.common_lib.enums.loan.LoanStatus;
import com.kagimbz.common_lib.enums.loan.LoanStructure;
import com.kagimbz.common_lib.enums.product.TenureType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Full loan representation returned on GET / POST / PUT.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoanResponse {
    private Long id;
    private Long customerId;
    private Long productId;
    private BigDecimal principalAmount;
    private BigDecimal outstandingBalance;
    private BigDecimal totalFeesApplied;
    private BigDecimal totalRepaid;
    private BigDecimal interestRate;
    private Integer tenureValue;
    private TenureType tenureType;
    private LoanStructure loanStructure;
    private Integer gracePeriodDays;
    private LocalDate disbursementDate;
    private LocalDate dueDate;
    private LocalDate consolidatedDueDate;
    private LoanStatus status;
    private String statusReason;
    private List<InstallmentResponse> installments;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
