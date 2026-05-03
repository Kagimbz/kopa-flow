package com.kagimbz.loan_service.event;

import com.kagimbz.common_lib.enums.customer.BalanceUpdateOperation;
import com.kagimbz.common_lib.enums.notification.NotificationEventType;
import com.kagimbz.loan_service.dto.response.CustomerSummary;
import com.kagimbz.loan_service.model.Loan;
import lombok.Getter;
import org.springframework.context.ApplicationEvent;

import java.math.BigDecimal;

/**
 * Internal Spring ApplicationEvent published at the end of a @Transactional method.
 */
@Getter
public class LoanDomainEvent extends ApplicationEvent {

    private final NotificationEventType type;
    private final Loan loan;
    private final CustomerSummary customer;

    /** Amount relevant to the event - repayment amount, fee amount, etc. */
    private final BigDecimal amount;

    /**
     * Whether the customer's outstanding balance should be
     * increased (disbursement) or decreased (repayment / cancellation / write-off).
     */
    private final BalanceUpdateOperation balanceOperation;

    public LoanDomainEvent(
            Object source,
            NotificationEventType type,
            Loan loan,
            CustomerSummary customer,
            BigDecimal amount,
            BalanceUpdateOperation balanceOperation
    ) {
        super(source);
        this.type       = type;
        this.loan       = loan;
        this.customer   = customer;
        this.amount     = amount;
        this.balanceOperation = balanceOperation;
    }
}
