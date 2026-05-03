package com.kagimbz.loan_service.service;

import com.kagimbz.common_lib.enums.customer.BalanceUpdateOperation;
import com.kagimbz.common_lib.enums.loan.LoanInstallmentStatus;
import com.kagimbz.common_lib.enums.loan.LoanStatus;
import com.kagimbz.common_lib.enums.loan.LoanStructure;
import com.kagimbz.common_lib.enums.loan.LoanTransactionType;
import com.kagimbz.common_lib.enums.notification.NotificationEventType;
import com.kagimbz.common_lib.enums.product.FeeCalculationType;
import com.kagimbz.common_lib.enums.product.FeeType;
import com.kagimbz.common_lib.enums.product.TenureType;
import com.kagimbz.common_lib.exception.BusinessException;
import com.kagimbz.common_lib.exception.ResourceNotFoundException;
import com.kagimbz.loan_service.dto.request.CreateLoanRequest;
import com.kagimbz.loan_service.dto.request.LoanStatusUpdateRequest;
import com.kagimbz.loan_service.dto.request.RepaymentRequest;
import com.kagimbz.loan_service.dto.response.*;
import com.kagimbz.loan_service.event.LoanDomainEvent;
import com.kagimbz.loan_service.model.Loan;
import com.kagimbz.loan_service.model.LoanInstallment;
import com.kagimbz.loan_service.model.LoanTransaction;
import com.kagimbz.loan_service.repository.LoanInstallmentRepository;
import com.kagimbz.loan_service.repository.LoanRepository;
import com.kagimbz.loan_service.repository.LoanTransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Business logic for loan lifecycle management.
 *
 * Responsibilities:
 *  1. Loan creation - validates limits, snapshots product config.
 *  2. Disbursement - transitions PENDING -> ACTIVE, creates installment records.
 *  3. Repayment - allocates payment across installments (oldest first), transitions to CLOSED.
 *  4. State transitions - CANCEL, WRITE_OFF.
 *  5. Repayment schedule generation (lump sum and installment).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LoanService {

    private final LoanRepository loanRepository;
    private final LoanInstallmentRepository installmentRepository;
    private final LoanTransactionRepository transactionRepository;
    private final ExternalServiceClient externalClient;
    private final ApplicationEventPublisher eventPublisher;

    // Create

    /**
     * Creates a loan record in PENDING state.
     *
     * Steps:
     * 1. Fetch product config from product-service.
     * 2. Fetch customer profile from customer-service.
     * 3. Validate principal within product range and customer available limit.
     * 4. Build the loan.
     * 5. Persist the loan.
     * 6. Dispatch LOAN_CREATED notification.
     */
    @Transactional
    public LoanResponse createLoan(CreateLoanRequest request) {
        // 1. Resolve product
        ProductSummary product = externalClient.getProduct(request.getProductId());
        if (product == null) {
            throw new ResourceNotFoundException("Product", request.getProductId());
        }

        // 2. Resolve customer
        CustomerSummary customer = externalClient.getCustomer(request.getCustomerId());
        if (customer == null) {
            throw new ResourceNotFoundException("Customer", request.getCustomerId());
        }

        // 3. Validate amounts
        BigDecimal principal = validateAndGetPrincipal(request, product, customer);

        // 4. Build loan entity
        Loan loan = Loan.builder()
                .customerId(request.getCustomerId())
                .productId(request.getProductId())
                .principalAmount(principal)
                .outstandingBalance(principal)
                .interestRate(product.getInterestRate())
                .tenureValue(product.getTenureValue())
                .tenureType(product.getTenureType())
                .loanStructure(product.getLoanStructure())
                .gracePeriodDays(product.getGracePeriodDays())
                .status(LoanStatus.PENDING)
                .build();

        // Consolidated billing
        if (Boolean.TRUE.equals(request.getUseConsolidatedBilling())
                && Boolean.TRUE.equals(product.getConsolidatedBillingEnabled())
                && request.getConsolidatedDueDate() != null) {
            loan.setConsolidatedDueDate(request.getConsolidatedDueDate());
        }

        // 5. Persist
        Loan saved = loanRepository.save(loan);
        log.info("Created loan id={} for customerId={}", saved.getId(), saved.getCustomerId());

        // 6. Notify after DB commit
        eventPublisher.publishEvent(new LoanDomainEvent(this, NotificationEventType.LOAN_CREATED, saved, customer, null, null));

        return mapToResponse(saved);
    }

    // Disburse

    /**
     * Disburses a PENDING loan: PENDING -> ACTIVE.
     *
     * Post-disbursement actions:
     * - Applies the service fee (if any) immediately.
     * - Calculates due date from today + tenure.
     * - Generates the repayment schedule (installments).
     * - Records a DISBURSEMENT ledger entry.
     * - Increments the customer's outstanding balance via customer-service.
     */
    @Transactional
    public LoanResponse disburseLoan(Long loanId) {
        Loan loan = findOrThrow(loanId);

        if (!Objects.equals(loan.getStatus(), LoanStatus.PENDING)) {
            throw new BusinessException("Only PENDING loans can be disbursed. Current status: "
                    + loan.getStatus());
        }

        ProductSummary product = externalClient.getProduct(loan.getProductId());
        if (product == null) {
            throw new ResourceNotFoundException("Product", loan.getProductId());
        }

        // Apply service fee
        if (product.getFees() != null) {
            product.getFees().stream()
                    .filter(f -> Objects.equals(f.getFeeType(), FeeType.SERVICE_FEE))
                    .findFirst()
                    .ifPresent(fee -> {
                        BigDecimal feeAmount = calculateFeeAmount(fee, loan.getPrincipalAmount());
                        loan.setTotalFeesApplied(loan.getTotalFeesApplied().add(feeAmount));
                        loan.setOutstandingBalance(loan.getOutstandingBalance().add(feeAmount));
                        recordTransaction(loan, LoanTransactionType.FEE_APPLIED, feeAmount,
                                "Service fee applied at disbursement", null);
                    });
        }

        // Mutate loan
        LocalDate today = LocalDate.now();
        loan.setDisbursementDate(today);
        loan.setDueDate(calculateDueDate(today, loan.getTenureValue(), loan.getTenureType()));
        loan.setStatus(LoanStatus.ACTIVE);

        // Build repayment schedule
        buildInstallmentSchedule(loan);

        // Record disbursement transaction
        recordTransaction(loan, LoanTransactionType.DISBURSEMENT, loan.getPrincipalAmount(),
                "Loan disbursed to customer", null);

        Loan saved = loanRepository.save(loan);

        // Increment customer's outstanding balance & send notification after DB commit
        CustomerSummary customer = externalClient.getCustomer(loan.getCustomerId());

        eventPublisher.publishEvent(new LoanDomainEvent(this, NotificationEventType.LOAN_DISBURSED, saved, customer, loan.getPrincipalAmount(), BalanceUpdateOperation.INCREASE));

        log.info("Disbursed loan id={}, dueDate={}", loanId, loan.getDueDate());
        return mapToResponse(saved);
    }

    // Repayment

    /**
     * Processes a repayment against a loan.
     *
     * Allocation strategy - oldest unpaid installment first:
     * 1. Find all pending/partial installments ordered by number.
     * 2. Allocate incoming payment greedily to each until exhausted.
     * 3. Mark installments PAID/PARTIALLY_PAID as appropriate.
     * 4. Update loan outstanding balance.
     * 5. Close loan if fully repaid.
     * 6. Decrement customer outstanding balance.
     */
    @Transactional
    public LoanResponse processRepayment(Long loanId, RepaymentRequest request) {
        Loan loan = findOrThrow(loanId);

        if (loan.getStatus() == LoanStatus.CLOSED
                || loan.getStatus() == LoanStatus.CANCELLED
                || loan.getStatus() == LoanStatus.WRITTEN_OFF
        ) {
            throw new BusinessException("Cannot repay a loan in status: " + loan.getStatus());
        }

        BigDecimal payment = request.getAmount();

        if (payment.compareTo(loan.getOutstandingBalance()) > 0) {
            throw new BusinessException(
                    "Repayment amount " + payment + " exceeds outstanding balance "
                            + loan.getOutstandingBalance()
            );
        }

        // Allocate payment across installments (oldest first)
        List<LoanInstallment> pending = installmentRepository.findPendingInstallments(
                loanId,
                List.of(
                        LoanInstallmentStatus.PENDING,
                        LoanInstallmentStatus.DUE,
                        LoanInstallmentStatus.PARTIALLY_PAID,
                        LoanInstallmentStatus.OVERDUE
                )
        );

        BigDecimal remaining = payment;
        for (LoanInstallment inst : pending) {
            if (remaining.compareTo(BigDecimal.ZERO) <= 0) break;

            BigDecimal due = inst.getRemainingAmount();
            if (remaining.compareTo(due) >= 0) {
                // Full installment payment
                inst.setAmountPaid(inst.getTotalDueAmount());
                inst.setStatus(LoanInstallmentStatus.PAID);
                inst.setPaidDate(LocalDate.now());
                remaining = remaining.subtract(due);
            } else {
                // Partial payment
                inst.setAmountPaid(inst.getAmountPaid().add(remaining));
                inst.setStatus(LoanInstallmentStatus.PARTIALLY_PAID);

                remaining = BigDecimal.ZERO;
            }
            installmentRepository.save(inst);
        }

        // Update loan balances
        loan.setTotalRepaid(loan.getTotalRepaid().add(payment));
        loan.setOutstandingBalance(loan.getOutstandingBalance().subtract(payment));

        // Record ledger entry
        recordTransaction(loan, LoanTransactionType.REPAYMENT, payment, "Repayment received",
                request.getReference());

        // Close loan if fully repaid
        if (loan.getOutstandingBalance().compareTo(BigDecimal.ZERO) <= 0) {
            loan.setStatus(LoanStatus.CLOSED);
            loan.setOutstandingBalance(BigDecimal.ZERO);
            log.info("Loan id={} fully repaid and closed", loanId);
        }

        Loan saved = loanRepository.save(loan);

        // Decrement customer outstanding balance & send notification after DB commit
        CustomerSummary customer = externalClient.getCustomer(loan.getCustomerId());

        NotificationEventType eventType = LoanStatus.CLOSED == saved.getStatus()
                ? NotificationEventType.LOAN_CLOSED
                : NotificationEventType.LOAN_REPAYMENT;

        eventPublisher.publishEvent(new LoanDomainEvent(this, eventType, saved, customer, payment, BalanceUpdateOperation.DECREASE));

        return mapToResponse(saved);
    }

    // Cancel

    @Transactional
    public LoanResponse cancelLoan(Long loanId, LoanStatusUpdateRequest request) {
        Loan loan = findOrThrow(loanId);

        if (loan.getStatus() != LoanStatus.PENDING && loan.getStatus() != LoanStatus.ACTIVE) {
            throw new BusinessException("Only PENDING or ACTIVE loans can be cancelled");
        }

        // If already disbursed, can only cancel within grace period
        if (loan.getStatus() == LoanStatus.ACTIVE && loan.getDisbursementDate() != null) {
            LocalDate graceCutoff = loan.getDisbursementDate().plusDays(loan.getGracePeriodDays());
            if (LocalDate.now().isAfter(graceCutoff)) {
                throw new BusinessException("Grace period expired. Loan cannot be cancelled after " + graceCutoff);
            }
        }

        loan.setStatus(LoanStatus.CANCELLED);
        loan.setStatusReason(request.getReason());

        /*
         If already disbursed, record a cancellation repayment so the ledger shows zero outstanding balance.
         The actual fund recovery happens outside this system.
         */
        if (loan.getDisbursementDate() != null) {
            recordTransaction(loan, LoanTransactionType.REPAYMENT, loan.getPrincipalAmount(), "Loan cancelled within grace period - principal refund expected", null);
            loan.setOutstandingBalance(BigDecimal.ZERO);
            loan.setTotalRepaid(loan.getPrincipalAmount());
        }

        Loan saved = loanRepository.save(loan);

        if (loan.getDisbursementDate() != null) {
            CustomerSummary customer = externalClient.getCustomer(loan.getCustomerId());
            eventPublisher.publishEvent(new LoanDomainEvent(this, NotificationEventType.LOAN_CANCELLED, saved, customer, loan.getPrincipalAmount(), BalanceUpdateOperation.DECREASE));
        }

        log.info("Cancelled loan id={}", loanId);
        return mapToResponse(saved);
    }

    // Write off

    @Transactional
    public LoanResponse writeOffLoan(Long loanId, LoanStatusUpdateRequest request) {
        Loan loan = findOrThrow(loanId);

        if (loan.getStatus() != LoanStatus.OVERDUE) {
            throw new BusinessException("Only OVERDUE loans can be written off");
        }

        recordTransaction(loan, LoanTransactionType.WRITE_OFF, loan.getOutstandingBalance(),
                "Loan written off: " + request.getReason(), null);

        BigDecimal balanceAtWriteOff = loan.getOutstandingBalance();

        loan.setOutstandingBalance(BigDecimal.ZERO);
        loan.setStatus(LoanStatus.WRITTEN_OFF);
        loan.setStatusReason(request.getReason());
        Loan saved = loanRepository.save(loan);

        CustomerSummary customer = externalClient.getCustomer(loan.getCustomerId());

        // Decrement customer balance by written-off amount & send notification after DB commit
        eventPublisher.publishEvent(new LoanDomainEvent(this, NotificationEventType.LOAN_WRITTEN_OFF, saved, customer, balanceAtWriteOff, BalanceUpdateOperation.DECREASE));

        log.info("Written off loan id={}", loanId);
        return mapToResponse(saved);
    }

    // Read

    @Transactional(readOnly = true)
    public LoanResponse getLoanById(Long id) {
        return mapToResponse(findOrThrow(id));
    }

    @Transactional(readOnly = true)
    public List<LoanResponse> getLoansByCustomer(Long customerId) {
        return loanRepository.findByCustomerId(customerId)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<TransactionResponse> getLoanTransactions(Long loanId) {
        findOrThrow(loanId); // ensure loan exists
        return transactionRepository.findByLoanIdOrderByTransactionDateAsc(loanId)
                .stream()
                .map(t -> TransactionResponse.builder()
                        .id(t.getId())
                        .loanId(loanId)
                        .transactionType(t.getTransactionType())
                        .amount(t.getAmount())
                        .description(t.getDescription())
                        .reference(t.getReference())
                        .transactionDate(t.getTransactionDate())
                        .build())
                .collect(Collectors.toList());
    }

    // Installment schedule builder

    /**
     * Generates the repayment schedule for a loan based on its structure.
     *
     * LUMP_SUM    - one installment = full principal + total interest.
     * INSTALLMENT - N equal installments using the standard amortization formula:
     *
     *   monthlyRate = annualRate / 12;
     *   EMI = P × r × (1+r)^n / ((1+r)^n − 1).
     *
     * For DAYS tenure the daily rate = annualRate / 365.
     */
    private void buildInstallmentSchedule(Loan loan) {
        int n = loan.getTenureValue();
        BigDecimal principal = loan.getPrincipalAmount();
        BigDecimal annualRate = loan.getInterestRate();
        BigDecimal fees = loan.getTotalFeesApplied();

        if (LoanStructure.LUMP_SUM == loan.getLoanStructure()) {
            // Simple interest for the full term
            BigDecimal interest = computeSimpleInterest(principal, annualRate, n, loan.getTenureType());
            LoanInstallment inst = LoanInstallment.builder()
                    .installmentNumber(1)
                    .principalAmount(principal)
                    .interestAmount(interest)
                    .feesAmount(fees)
                    .totalDueAmount(principal.add(fees)) //Interest will be accrued later when due
                    .dueDate(loan.getDueDate())
                    .status(LoanInstallmentStatus.PENDING)
                    .build();
            loan.addInstallment(inst);
        } else {
            // Installment loan - equal monthly payments (EMI)
            BigDecimal periodRate = Objects.equals(TenureType.MONTHS, loan.getTenureType())
                    ? annualRate.divide(BigDecimal.valueOf(12), 10, RoundingMode.HALF_UP)
                    : annualRate.divide(BigDecimal.valueOf(365), 10, RoundingMode.HALF_UP);

            BigDecimal periodFee = fees.divide(BigDecimal.valueOf(n), 2, RoundingMode.HALF_UP);

            BigDecimal emi = calculateEmi(principal, periodRate, n);

            // Used to monitor rounding loss
            BigDecimal principalBalance = principal;
            BigDecimal feeBalance = fees;

            for (int i = 1; i <= n; i++) {
                BigDecimal interestPortion = principalBalance.multiply(periodRate)
                        .setScale(2, RoundingMode.HALF_UP);
                BigDecimal principalPortion = emi.subtract(interestPortion)
                        .setScale(2, RoundingMode.HALF_UP);
                // Last installment absorbs rounding
                if (i == n) {
                    principalPortion = principalBalance;
                    periodFee = feeBalance;
                }

                BigDecimal total = principalPortion.add(periodFee); //Interest will be accrued later when due

                LocalDate instDueDate = Objects.equals(TenureType.MONTHS, loan.getTenureType())
                        ? loan.getDisbursementDate().plusMonths(i)
                        : loan.getDisbursementDate().plusDays(i);

                LoanInstallment inst = LoanInstallment.builder()
                        .installmentNumber(i)
                        .principalAmount(principalPortion)
                        .interestAmount(interestPortion)
                        .feesAmount(periodFee)
                        .totalDueAmount(total)
                        .dueDate(instDueDate)
                        .status(LoanInstallmentStatus.PENDING)
                        .build();
                loan.addInstallment(inst);

                principalBalance = principalBalance.subtract(principalPortion);
                feeBalance = feeBalance.subtract(periodFee);
            }
        }
    }

    /** EMI = P × r(1+r)^n / ((1+r)^n − 1) */
    private BigDecimal calculateEmi(BigDecimal principal, BigDecimal periodRate, int n) {
        if (periodRate.compareTo(BigDecimal.ZERO) == 0) {
            return principal.divide(BigDecimal.valueOf(n), 2, RoundingMode.HALF_UP);
        }

        BigDecimal onePlusR = BigDecimal.ONE.add(periodRate);
        BigDecimal numerator = principal.multiply(periodRate)
                .multiply(onePlusR.pow(n));

        BigDecimal denominator = onePlusR.pow(n).subtract(BigDecimal.ONE);

        return numerator.divide(denominator, 2, RoundingMode.HALF_UP);
    }

    /** Simple interest = P × r × t (where t is expressed in years). */
    private BigDecimal computeSimpleInterest(
            BigDecimal principal,
            BigDecimal annualRate,
            int tenure,
            TenureType tenureType
    ) {
        double t = Objects.equals(TenureType.MONTHS, tenureType)
                ? tenure / 12.0
                : tenure / 365.0;
        return principal.multiply(annualRate)
                .multiply(BigDecimal.valueOf(t))
                .setScale(2, RoundingMode.HALF_UP);
    }


    // Helper methods

    private static BigDecimal validateAndGetPrincipal(CreateLoanRequest request, ProductSummary product, CustomerSummary customer) {
        BigDecimal principal = request.getPrincipalAmount();

        if (principal.compareTo(product.getMinimumAmount()) < 0 || principal.compareTo(product.getMaximumAmount()) > 0) {
            throw new BusinessException(
                    String.format("Principal %s is outside product range [%s, %s]",
                            principal, product.getMinimumAmount(), product.getMaximumAmount()
                    )
            );
        }

        if (principal.compareTo(customer.getAvailableLimit()) > 0) {
            throw new BusinessException("Requested amount exceeds customer's available loan limit of "
                    + customer.getAvailableLimit()
            );
        }
        return principal;
    }

    private LocalDate calculateDueDate(LocalDate from, int value, TenureType type) {
        return Objects.equals(TenureType.MONTHS, type)
                ? from.plusMonths(value)
                : from.plusDays(value);
    }

    private BigDecimal calculateFeeAmount(FeeSummary fee, BigDecimal principal) {
        return Objects.equals(FeeCalculationType.PERCENTAGE, fee.getCalculationType())
                ? principal.multiply(fee.getAmount()).setScale(2, RoundingMode.HALF_UP)
                : fee.getAmount();
    }

    private void recordTransaction(
            Loan loan,
            LoanTransactionType type,
            BigDecimal amount,
            String description,
            String reference
    ) {
        LoanTransaction tx = LoanTransaction.builder()
                .loan(loan)
                .transactionType(type)
                .amount(amount)
                .description(description)
                .reference(reference)
                .build();
        transactionRepository.save(tx);
    }

    private Loan findOrThrow(Long id) {
        return loanRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Loan", id));
    }

    public LoanResponse mapToResponse(Loan loan) {
        List<InstallmentResponse> instResponses = loan.getInstallments().stream()
                .map(i -> InstallmentResponse.builder()
                        .id(i.getId())
                        .installmentNumber(i.getInstallmentNumber())
                        .principalAmount(i.getPrincipalAmount())
                        .interestAmount(i.getInterestAmount())
                        .feesAmount(i.getFeesAmount())
                        .totalDueAmount(i.getTotalDueAmount())
                        .amountPaid(i.getAmountPaid())
                        .remainingAmount(i.getRemainingAmount())
                        .dueDate(i.getDueDate())
                        .paidDate(i.getPaidDate())
                        .status(i.getStatus())
                        .build())
                .collect(Collectors.toList());

        return LoanResponse.builder()
                .id(loan.getId())
                .customerId(loan.getCustomerId())
                .productId(loan.getProductId())
                .principalAmount(loan.getPrincipalAmount())
                .outstandingBalance(loan.getOutstandingBalance())
                .totalFeesApplied(loan.getTotalFeesApplied())
                .totalRepaid(loan.getTotalRepaid())
                .interestRate(loan.getInterestRate())
                .tenureValue(loan.getTenureValue())
                .tenureType(loan.getTenureType())
                .loanStructure(loan.getLoanStructure())
                .disbursementDate(loan.getDisbursementDate())
                .dueDate(loan.getDueDate())
                .consolidatedDueDate(loan.getConsolidatedDueDate())
                .status(loan.getStatus())
                .statusReason(loan.getStatusReason())
                .installments(instResponses)
                .createdAt(loan.getCreatedAt())
                .updatedAt(loan.getUpdatedAt())
                .build();
    }
}
