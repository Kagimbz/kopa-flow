package com.kagimbz.loan_service.repository;

import com.kagimbz.common_lib.enums.loan.LoanInstallmentStatus;
import com.kagimbz.loan_service.model.LoanInstallment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

/** Spring Data JPA repository for LoanInstallment. */
@Repository
public interface LoanInstallmentRepository extends JpaRepository<LoanInstallment, Long> {

    /** Find all loan installments (ordered by installment number) belonging to the specified loan. */
    List<LoanInstallment> findByLoanIdOrderByInstallmentNumber(Long loanId);

    /** Find unpaid installments for the specified loan -
     * PENDING/DUE/PARTIALLY_PAID/OVERDUE in sequence order.
     */
    @Query("""
            SELECT i
            FROM LoanInstallment i
            WHERE i.loan.id = :loanId
            AND i.status IN :statuses
            ORDER BY i.installmentNumber ASC
            """
    )
    List<LoanInstallment> findPendingInstallments(
            @Param("loanId") Long loanId,
            @Param("statuses") List<LoanInstallmentStatus> statuses
    );

    /** Find all installments due on the given date (PENDING/PARTIALLY_PAID) - for the sweep jobs. */
    @Query("""
            SELECT i
            FROM LoanInstallment i
            WHERE i.dueDate = :dueDate
            AND i.status IN (
            com.kagimbz.common_lib.enums.loan.LoanInstallmentStatus.PENDING,
            com.kagimbz.common_lib.enums.loan.LoanInstallmentStatus.PARTIALLY_PAID
            )
            AND i.loan.status <> com.kagimbz.common_lib.enums.loan.LoanStatus.CANCELLED
            """
    )
    List<LoanInstallment> findInstallmentsDueOnGivenDate(@Param("today") LocalDate dueDate);

    /** Find all installments that are past due date and not fully paid - for the sweep job. */
    @Query("""
            SELECT i
            FROM LoanInstallment i
            WHERE i.dueDate < :today
            AND i.status IN (
            com.kagimbz.common_lib.enums.loan.LoanInstallmentStatus.PARTIALLY_PAID,
            com.kagimbz.common_lib.enums.loan.LoanInstallmentStatus.OVERDUE
            )
            AND i.loan.status NOT IN (
            com.kagimbz.common_lib.enums.loan.LoanStatus.CANCELLED,
            com.kagimbz.common_lib.enums.loan.LoanStatus.WRITTEN_OFF
            )
            """
    )
    List<LoanInstallment> findOverdueInstallments(@Param("today") LocalDate today);
}
