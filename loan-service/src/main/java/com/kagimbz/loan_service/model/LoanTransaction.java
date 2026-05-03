package com.kagimbz.loan_service.model;

import com.kagimbz.common_lib.enums.loan.LoanTransactionType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Immutable audit ledger for all money movements on a loan.
 * Transaction types are captured under {@link LoanTransactionType}.
 * Entries are append-only; never updated or deleted.
 */
@Entity
@Table(
        name = "loan_transactions",
        indexes = {
                @Index(name = "idx_txn_loan_date", columnList = "loan_id, transaction_date")
        }
)
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoanTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "loan_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Loan loan;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private LoanTransactionType transactionType;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(length = 500)
    private String description;

    /**
     * External reference (payment gateway transaction ID, M-Pesa receipt etc.)
     * Null for system-generated entries like fee applications.
     */
    @Column
    private String reference;

    @CreationTimestamp
    @Column(updatable = false, nullable = false)
    private LocalDateTime transactionDate;
}
