package com.kagimbz.loan_service.dto.response;

import com.kagimbz.common_lib.enums.loan.LoanTransactionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Loan transaction representation.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransactionResponse {
    private Long id;
    private Long loanId;
    private LoanTransactionType transactionType;
    private BigDecimal amount;
    private String description;
    private String reference;
    private LocalDateTime transactionDate;
}
