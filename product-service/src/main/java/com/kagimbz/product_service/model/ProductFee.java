package com.kagimbz.product_service.model;

import com.kagimbz.common_lib.enums.product.FeeCalculationType;
import com.kagimbz.common_lib.enums.product.FeeType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

/**
 * Represents a single configurable fee on a loan product.
 *
 * Fee types (controlled by {@code feeType}):
 *
 * SERVICE_FEE -> One-time charge at origination (fixed amount or % of amount)
 * DAILY_FEE   -> Accrues daily on the outstanding balance
 * LATE_FEE    -> Applied when payment is {@code daysAfterDue} overdue
 *
 * When {@code calculationType == PERCENTAGE}, the {@code amount} column holds
 * the rate (e.g. 0.05 = 5%). The loan-service resolves the actual cash value.
 */
@Entity
@Table(name = "product_fees")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductFee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "loan_product_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private LoanProduct loanProduct;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private FeeType feeType;

    /** FIXED = flat amount; PERCENTAGE = rate applied to principal/balance. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private FeeCalculationType calculationType;

    /**
     * The fee amount. Interpretation depends on {@code calculationType}:
     * - FIXED:      e.g. 500.00
     * - PERCENTAGE: e.g. 0.05  (5%)
     */
    @Column(nullable = false, precision = 10, scale = 4)
    private BigDecimal amount;

    /**
     * For LATE_FEE only: how many days after a payment's due date before
     * this fee is triggered. Ignored for other fee types.
     */
    @Column
    @Builder.Default
    private Integer daysAfterDue = 0;

    @Column
    private String description;
}
