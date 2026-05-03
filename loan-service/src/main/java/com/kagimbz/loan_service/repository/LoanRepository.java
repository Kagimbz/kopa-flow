package com.kagimbz.loan_service.repository;

import com.kagimbz.common_lib.enums.loan.LoanStatus;
import com.kagimbz.loan_service.model.Loan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

/** Spring Data JPA repository for Loan. */
@Repository
public interface LoanRepository extends JpaRepository<Loan, Long> {

    /** Find all loans belonging to the specified customer. */
    List<Loan> findByCustomerId(Long customerId);

    /** Filter loans belonging to the specified customer by status. */
    List<Loan> findByCustomerIdAndStatus(Long customerId, LoanStatus status);

    /** Filter loans by status. */
    List<Loan> findByStatusIn(List<LoanStatus> status);

    /**
     * Find all ACTIVE loans whose due date has passed today.
     * Used by the sweep job to transition loans to OVERDUE state.
     */
    @Query("""
            SELECT l
            FROM Loan l
            WHERE l.status = com.kagimbz.common_lib.enums.loan.LoanStatus.ACTIVE
            AND l.dueDate < :today
            """
    )
    List<Loan> findActiveLoansOverdue(@Param("today") LocalDate today);

    /**
     * Find OVERDUE loans that have been in that state for a long time
     * (candidates for write-off). The threshold date is configurable.
     */
    @Query("""
            SELECT l
            FROM Loan l
            WHERE l.status = com.kagimbz.common_lib.enums.loan.LoanStatus.OVERDUE
            AND l.dueDate < :thresholdDate
            """
    )
    List<Loan> findLoansForWriteOff(@Param("thresholdDate") LocalDate thresholdDate);
}
