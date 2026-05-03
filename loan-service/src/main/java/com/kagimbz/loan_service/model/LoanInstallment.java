package com.kagimbz.loan_service.model;

import com.kagimbz.common_lib.enums.loan.LoanInstallmentStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Represents a single billing/repayment period.
 *
 * For LUMP_SUM loans a single installment is created (installmentNumber=1).
 * For INSTALLMENT loans one row is created per period (installmentNumber=N periods).
 *
 * Status changes are captured under {@link LoanInstallmentStatus}
 */
@Entity
@Table(
        name = "loan_installments",
        indexes = {
                @Index(name = "idx_installment_loan_status", columnList = "loan_id, status"),
                @Index(name = "idx_installment_due_date_status", columnList = "due_date, status")
        }
)
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoanInstallment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "loan_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Loan loan;

    /** 1-based sequence number within the loan. */
    @Column(nullable = false)
    private Integer installmentNumber;

    /** principal amount of this installment. */
    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal principalAmount;

    /** interest portion of this installment. */
    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal interestAmount;

    /** fees accrued for this period. */
    @Column(nullable = false, precision = 15, scale = 2)
    @Builder.Default
    private BigDecimal feesAmount = BigDecimal.ZERO;

    /** Total amount the customer must pay: principal + interest + fees. */
    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal totalDueAmount;

    @Column(nullable = false, precision = 15, scale = 2)
    @Builder.Default
    private BigDecimal amountPaid = BigDecimal.ZERO;

    @Column(nullable = false)
    private LocalDate dueDate;

    private LocalDate paidDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private LoanInstallmentStatus status = LoanInstallmentStatus.PENDING;

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime createdAt;


    // Helper methods

    public BigDecimal getRemainingAmount() {
        return totalDueAmount.subtract(amountPaid);
    }

    /**
     * <pre>An installment is overdue when:
     *1. It is not fully paid, AND
     *2. Today is strictly after the due date.</pre>
     */
    public boolean isOverdue() {
        return !Objects.equals(status, LoanInstallmentStatus.PAID) && LocalDate.now().isAfter(dueDate);
    }
}
