package com.kagimbz.loan_service.scheduler;

import com.kagimbz.common_lib.enums.customer.BalanceUpdateOperation;
import com.kagimbz.common_lib.enums.loan.LoanInstallmentStatus;
import com.kagimbz.common_lib.enums.loan.LoanStatus;
import com.kagimbz.common_lib.enums.loan.LoanTransactionType;
import com.kagimbz.common_lib.enums.notification.NotificationEventType;
import com.kagimbz.common_lib.enums.product.FeeCalculationType;
import com.kagimbz.common_lib.enums.product.FeeType;
import com.kagimbz.loan_service.event.LoanDomainEvent;
import com.kagimbz.loan_service.model.Loan;
import com.kagimbz.loan_service.model.LoanInstallment;
import com.kagimbz.loan_service.model.LoanTransaction;
import com.kagimbz.loan_service.repository.LoanInstallmentRepository;
import com.kagimbz.loan_service.repository.LoanRepository;
import com.kagimbz.loan_service.repository.LoanTransactionRepository;
import com.kagimbz.loan_service.service.ExternalServiceClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Scheduled background jobs that run automatically to:
 *
 * 1. {@code markOverdueLoans}      - daily at midnight: ACTIVE -> OVERDUE for expired due dates.
 * 2. {@code applyDailyFees}        - daily at 01:00: charges daily fees on ACTIVE/OVERDUE loans.
 * 3. {@code applyLateFees}         - daily at 02:00: applies late fees on overdue installments.
 * 4. {@code sendDueDateReminders}  - daily at 08:00: notifies customers 3 days before due date.
 * 5. {@code processWriteOffs}      - weekly: writes off overdue loans past configurable threshold.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LoanSweepScheduler {

    private final LoanRepository loanRepository;
    private final LoanInstallmentRepository installmentRepository;
    private final LoanTransactionRepository transactionRepository;
    private final ExternalServiceClient externalClient;
    private final ApplicationEventPublisher eventPublisher;

    /** Number of days a loan is OVERDUE before it becomes a write-off candidate. */
    @Value("${kopa-flow.write-off-threshold-days:90}")
    private int writeOffThresholdDays;

    /** Number of days before the loan installment's due date that a reminder should be sent. */
    @Value("${kopa-flow.due-date-reminder-days:3}")
    private int dueDateReminderDays;

    // Job 1: Mark overdue loans

    /**
     * Runs daily at 00:01 AM.
     * Transitions ACTIVE loans whose due date has passed to OVERDUE.
     */
    @Scheduled(cron = "${kopa-flow.cron.mark-overdue-loans:0 1 0 * * *}")
    @Transactional
    public void markOverdueLoans() {
        LocalDate today = LocalDate.now();
        List<Loan> overdueLoans = loanRepository.findActiveLoansOverdue(today);

        log.info("Sweep: found {} loans to mark as OVERDUE", overdueLoans.size());

        for (Loan loan : overdueLoans) {
            loan.setStatus(LoanStatus.OVERDUE);
            loanRepository.save(loan);

            // Notify the customer their loan is now overdue after DB commit
            var customer = externalClient.getCustomer(loan.getCustomerId());
            eventPublisher.publishEvent(new LoanDomainEvent(this, NotificationEventType.LOAN_OVERDUE, loan, customer, null, null));
        }
    }

    // Job 2: Apply interest on due installments

    /**
     * Runs daily at 00:30 AM.
     * Finds due installments and applies their interest to the loan's
     * outstanding balance & installment's total due amount.
     */
    @Scheduled(cron = "${kopa-flow.cron.mark-due-installments:0 30 0 * * *}")
    @Transactional
    public void applyInterest() {
        LocalDate today = LocalDate.now();
        List<LoanInstallment> pendingInstallments = installmentRepository.findInstallmentsDueOnGivenDate(today);

        log.info("Sweep: applying interest for {} installments due", pendingInstallments.size());

        for (LoanInstallment inst : pendingInstallments) {
            Loan loan = inst.getLoan();

            inst.setTotalDueAmount(inst.getTotalDueAmount().add(inst.getInterestAmount()));
            if (Objects.equals(inst.getStatus(), LoanInstallmentStatus.PENDING)) inst.setStatus(LoanInstallmentStatus.DUE);
            installmentRepository.save(inst);

            loan.setOutstandingBalance(loan.getOutstandingBalance().add(inst.getInterestAmount()));

            LoanTransaction tx = LoanTransaction.builder()
                    .loan(loan)
                    .transactionType(LoanTransactionType.INTEREST_APPLIED)
                    .amount(inst.getInterestAmount())
                    .description("Interest applied: " + inst.getInterestAmount())
                    .build();
            transactionRepository.save(tx);

            loanRepository.save(loan);

            var customer = externalClient.getCustomer(loan.getCustomerId());
            eventPublisher.publishEvent(new LoanDomainEvent(this, NotificationEventType.INTEREST_APPLIED, loan, customer, inst.getInterestAmount(), null));
        }
    }

    // Job 3: Apply daily fees

    /**
     * Runs daily at 01:00 AM.
     * Applies the product's DAILY_FEE to all ACTIVE and OVERDUE loans.
     *
     * The fee is a percentage of the current outstanding balance.
     */
    @Scheduled(cron = "${kopa-flow.cron.apply-daily-fee:0 0 1 * * *}")
    @Transactional
    public void applyDailyFees() {
        List<Loan> loans = loanRepository.findByStatusIn(List.of(LoanStatus.ACTIVE, LoanStatus.OVERDUE));

        log.info("Sweep: applying daily fees to {} loans", loans.size());

        for (Loan loan : loans) {
            var product = externalClient.getProduct(loan.getProductId());

            if (product == null || product.getFees() == null) {
                if (product == null) log.error("Product with id {} not found", loan.getProductId());
                continue;
            }

            product.getFees()
                    .stream()
                    .filter(f -> Objects.equals(f.getFeeType(), FeeType.DAILY_FEE))
                    .findFirst()
                    .ifPresent(fee -> {
                        BigDecimal feeAmount;
                        if (Objects.equals(fee.getCalculationType(), FeeCalculationType.PERCENTAGE)) {
                            feeAmount = loan.getOutstandingBalance()
                                    .multiply(fee.getAmount())
                                    .setScale(2, RoundingMode.HALF_UP);
                        } else {
                            feeAmount = fee.getAmount();
                        }

                        if (feeAmount.compareTo(BigDecimal.ZERO) > 0) {
                            loan.setTotalFeesApplied(loan.getTotalFeesApplied().add(feeAmount));
                            loan.setOutstandingBalance(loan.getOutstandingBalance().add(feeAmount));

                            // Update the current installment's fee amount
                            List<LoanInstallment> pending = installmentRepository.findPendingInstallments(
                                    loan.getId(),
                                    List.of(
                                            LoanInstallmentStatus.PENDING,
                                            LoanInstallmentStatus.DUE,
                                            LoanInstallmentStatus.PARTIALLY_PAID,
                                            LoanInstallmentStatus.OVERDUE
                                    )
                            );
                            if (!pending.isEmpty()) {
                                LoanInstallment current = pending.get(0);
                                current.setFeesAmount(current.getFeesAmount().add(feeAmount));
                                current.setTotalDueAmount(current.getTotalDueAmount().add(feeAmount));
                                installmentRepository.save(current);
                            }

                            LoanTransaction tx = LoanTransaction.builder()
                                    .loan(loan)
                                    .transactionType(LoanTransactionType.FEE_APPLIED)
                                    .amount(feeAmount)
                                    .description("Daily fee applied")
                                    .build();
                            transactionRepository.save(tx);

                            loanRepository.save(loan);
                        }
                    });
        }
    }

    // Job 4: Apply late fees

    /**
     * Runs daily at 02:00 AM.
     * Finds overdue installments and applies the product's LATE_FEE if
     * the number of days past due has reached the fee's {@code daysAfterDue} threshold.
     */
    @Scheduled(cron = "${kopa-flow.cron.apply-late-fee:0 0 2 * * *}")
    @Transactional
    public void applyLateFees() {
        LocalDate today = LocalDate.now();
        List<LoanInstallment> overdueInstallments = installmentRepository.findOverdueInstallments(today);

        log.info("Sweep: checking late fees for {} overdue installments", overdueInstallments.size());

        for (LoanInstallment inst : overdueInstallments) {
            Loan loan = inst.getLoan();
            long daysOverdue = today.toEpochDay() - inst.getDueDate().toEpochDay();

            var product = externalClient.getProduct(loan.getProductId());
            if (product == null || product.getFees() == null) {
                if (product == null) log.error("Product with id {} not found", loan.getProductId());
                continue;
            }

            product.getFees()
                    .stream()
                    .filter(f -> Objects.equals(f.getFeeType(), FeeType.LATE_FEE)
                            && daysOverdue >= f.getDaysAfterDue())
                    .forEach(fee -> {
                        BigDecimal feeAmount;
                        if (Objects.equals(fee.getCalculationType(), FeeCalculationType.PERCENTAGE)) {
                            feeAmount = inst.getTotalDueAmount()
                                    .multiply(fee.getAmount())
                                    .setScale(2, RoundingMode.HALF_UP);
                        } else {
                            feeAmount = fee.getAmount();
                        }

                        inst.setFeesAmount(inst.getFeesAmount().add(feeAmount));
                        inst.setTotalDueAmount(inst.getTotalDueAmount().add(feeAmount));
                        if (Objects.equals(inst.getStatus(), LoanInstallmentStatus.DUE)) inst.setStatus(LoanInstallmentStatus.OVERDUE);
                        installmentRepository.save(inst);

                        loan.setTotalFeesApplied(loan.getTotalFeesApplied().add(feeAmount));
                        loan.setOutstandingBalance(loan.getOutstandingBalance().add(feeAmount));

                        LoanTransaction tx = LoanTransaction.builder()
                                .loan(loan)
                                .transactionType(LoanTransactionType.FEE_APPLIED)
                                .amount(feeAmount)
                                .description("Late fee applied: " + daysOverdue + " days overdue")
                                .build();
                        transactionRepository.save(tx);

                        loanRepository.save(loan);

                        var customer = externalClient.getCustomer(loan.getCustomerId());
                        eventPublisher.publishEvent(new LoanDomainEvent(this, NotificationEventType.LATE_FEE_APPLIED, loan, customer, feeAmount, null));
                    });
        }
    }

    // Job 5: Due date reminders

    /**
     * Runs daily at 08:00 AM.
     * Sends a reminder N days before the loan installment's due date.
     */
    @Scheduled(cron = "${kopa-flow.cron.send-due-date-reminder:0 0 8 * * *}")
    @Transactional(readOnly = true)
    public void sendDueDateReminders() {
        LocalDate reminderDate = LocalDate.now().plusDays(dueDateReminderDays);
        List<LoanInstallment> upcomingInstallments = installmentRepository.findInstallmentsDueOnGivenDate(reminderDate);

        log.info("Sweep: sending due-date reminders for {} loans", upcomingInstallments.size());

        for (LoanInstallment installment : upcomingInstallments) {
            Loan loan = installment.getLoan();
            var customer = externalClient.getCustomer(loan.getCustomerId());
            eventPublisher.publishEvent(new LoanDomainEvent(this, NotificationEventType.DUE_DATE_REMINDER, loan, customer, null, null));
        }
    }

    // Job 6: Write-off

    /**
     * Runs every Sunday at 03:00 AM.
     * Loans that have been OVERDUE for longer than {@code writeOffThresholdDays}
     * are automatically written off.
     */
    @Scheduled(cron = "${kopa-flow.cron.process_write-offs:0 0 3 ? * SUN}")
    @Transactional
    public void processWriteOffs() {
        LocalDate thresholdDate = LocalDate.now().minusDays(writeOffThresholdDays);
        List<Loan> candidates = loanRepository.findLoansForWriteOff(thresholdDate);

        log.info("Sweep: writing off {} loans overdue > {} days", candidates.size(), writeOffThresholdDays);

        for (Loan loan : candidates) {
            BigDecimal balanceAtWriteOff = loan.getOutstandingBalance();

            LoanTransaction tx = LoanTransaction.builder()
                    .loan(loan)
                    .transactionType(LoanTransactionType.WRITE_OFF)
                    .amount(balanceAtWriteOff)
                    .description("Automatic write-off after " + writeOffThresholdDays + " days overdue")
                    .build();
            transactionRepository.save(tx);

            loan.setOutstandingBalance(BigDecimal.ZERO);
            loan.setStatus(LoanStatus.WRITTEN_OFF);
            loan.setStatusReason("Automatic write-off: overdue > " + writeOffThresholdDays + " days");
            loanRepository.save(loan);

            var customer = externalClient.getCustomer(loan.getCustomerId());
            eventPublisher.publishEvent(new LoanDomainEvent(this, NotificationEventType.LOAN_WRITTEN_OFF, loan, customer, balanceAtWriteOff, BalanceUpdateOperation.DECREASE));
        }
    }
}
