package com.kagimbz.loan_service.model;

import com.kagimbz.common_lib.enums.loan.LoanStatus;
import com.kagimbz.common_lib.enums.loan.LoanStructure;
import com.kagimbz.common_lib.enums.product.TenureType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Loan entity.
 * A Loan belongs to a customer and is created against a product configuration.
 *
 * State changes are captured under {@link LoanStatus}
 */
@Entity
@Table(
        name = "loans",
        indexes = {
                @Index(name = "idx_loan_customer", columnList = "customer_id"),
                @Index(name = "idx_loan_status", columnList = "status"),
                @Index(name = "idx_loan_status_due_date", columnList = "status, due_date")
        }
)
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Loan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    // Ownership

    /** FK to the customer who took out this loan (customer-service manages the record). */
    @Column(nullable = false)
    private Long customerId;

    /** ID of the product this loan was created against (product-service reference). */
    @Column(nullable = false)
    private Long productId;


    // Snapshot of product configuration at origination

    /** Copied from the product at loan creation. Product changes won't affect this loan. */
    @Column(nullable = false, precision = 5, scale = 4)
    private BigDecimal interestRate;

    @Column(nullable = false)
    private Integer tenureValue;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TenureType tenureType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private LoanStructure loanStructure;

    @Column(nullable = false)
    @Builder.Default
    private Integer gracePeriodDays = 0;


    // Amounts

    /** The amount approved and to be disbursed. */
    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal principalAmount;

    /** Running balance of unpaid principal. */
    @Column(nullable = false, precision = 15, scale = 2)
    @Builder.Default
    private BigDecimal outstandingBalance = BigDecimal.ZERO;

    /** Cumulative fees applied (service + daily + late). */
    @Column(nullable = false, precision = 15, scale = 2)
    @Builder.Default
    private BigDecimal totalFeesApplied = BigDecimal.ZERO;

    /** Total amount repaid so far. */
    @Column(nullable = false, precision = 15, scale = 2)
    @Builder.Default
    private BigDecimal totalRepaid = BigDecimal.ZERO;


    // Dates

    /** Date the loan was disbursed (null until status moves to ACTIVE). */
    private LocalDate disbursementDate;

    /** Calculated maturity/due date. */
    private LocalDate dueDate;

    /**
     * Consolidated due date - populated when the product has
     * consolidatedBillingEnabled=true and the customer opts in.
     */
    private LocalDate consolidatedDueDate;


    // Status

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private LoanStatus status = LoanStatus.PENDING;

    /** Notes captured when the loan is cancelled or written off. */
    @Column(length = 500)
    private String statusReason;


    // Installments

    /**
     * Populated only for INSTALLMENT-structure loans.
     * LUMP_SUM loans use a single "installment" for consistency.
     */
    @OneToMany(mappedBy = "loan", cascade = CascadeType.ALL, fetch = FetchType.LAZY, orphanRemoval = true)
    @Builder.Default
    private List<LoanInstallment> installments = new ArrayList<>();


    // Auditing

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;


    // Helper methods

    public void addInstallment(LoanInstallment installment) {
        installment.setLoan(this);
        this.installments.add(installment);
    }

    /** True if there is at least one unpaid or partially paid installment past its due date. */
    public boolean hasOverdueInstallments() {
        return installments.stream().anyMatch(LoanInstallment::isOverdue);
    }
}
