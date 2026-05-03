package com.kagimbz.loan_service.repository;

import com.kagimbz.loan_service.model.LoanTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/** Spring Data JPA repository for LoanTransaction. */
@Repository
public interface LoanTransactionRepository extends JpaRepository<LoanTransaction, Long> {

    /** Fetch full transaction history for a loan - ordered oldest first. */
    List<LoanTransaction> findByLoanIdOrderByTransactionDateAsc(Long loanId);
}
