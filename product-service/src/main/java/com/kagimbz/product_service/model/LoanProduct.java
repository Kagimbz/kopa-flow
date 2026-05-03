package com.kagimbz.product_service.model;

import com.kagimbz.common_lib.enums.loan.LoanStructure;
import com.kagimbz.common_lib.enums.product.TenureType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Entity representing a configurable loan product (e.g. "30-Day Payday Loan").
 *
 * Design notes:
 * - {@code interestRate} is the nominal annual rate. Actual interest logic
 *   lives in loan-service to avoid cross-service coupling.
 * - {@code consolidatedBillingEnabled} lets customers group multiple loans
 *   under one due date (see Loan Management spec).
 */
@Entity
@Table(
        name = "loan_products",
        indexes = {
                @Index(name = "idx_active", columnList = "active")
        }
)
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoanProduct {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    @Column(length = 1000)
    private String description;


    // Tenure configuration

    /** Numeric length of the loan term (e.g. 30 for "30 DAYS"). */
    @Column(nullable = false)
    private Integer tenureValue;

    /** Unit for the tenure: DAYS or MONTHS. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TenureType tenureType;


    // Amounts

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal minimumAmount;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal maximumAmount;

    /** Annual interest rate (e.g. 0.24 = 24%). */
    @Column(nullable = false, precision = 5, scale = 4)
    private BigDecimal interestRate;


    // Loan structure

    /** LUMP_SUM -> one repayment; INSTALLMENT -> periodic payments. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private LoanStructure loanStructure;


    // Billing cycle options

    /**
     * When true, the customer's loans under this product can be consolidated
     * onto a single due date rather than having independent due dates.
     */
    @Column(nullable = false)
    @Builder.Default
    private Boolean consolidatedBillingEnabled = false;

    /** Number of grace period days before late fees begin. */
    @Column(nullable = false)
    @Builder.Default
    private Integer gracePeriodDays = 0;

    @Column(nullable = false)
    @Builder.Default
    private Boolean active = true;


    // Fees

    /**
     * All fees associated with this product.
     */
    @OneToMany(mappedBy = "loanProduct", cascade = CascadeType.ALL, fetch = FetchType.EAGER, orphanRemoval = true)
    @Builder.Default
    private List<ProductFee> fees = new ArrayList<>();


    // Auditing

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;


    // Helper method to maintain bidirectional relationship

    /** Convenience method to add a fee and set back-reference in one call. */
    public void addFee(ProductFee fee) {
        fee.setLoanProduct(this);
        this.fees.add(fee);
    }
}
