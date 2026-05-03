package com.kagimbz.loan_service.dto.response;

import com.kagimbz.common_lib.enums.loan.LoanInstallmentStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Installment representation embedded inside a LoanResponse.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InstallmentResponse {
    private Long id;
    private Integer installmentNumber;
    private BigDecimal principalAmount;
    private BigDecimal interestAmount;
    private BigDecimal feesAmount;
    private BigDecimal totalDueAmount;
    private BigDecimal amountPaid;
    private BigDecimal remainingAmount;
    private LocalDate dueDate;
    private LocalDate paidDate;
    private LoanInstallmentStatus status;
}
