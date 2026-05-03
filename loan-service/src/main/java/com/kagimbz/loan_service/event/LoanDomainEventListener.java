package com.kagimbz.loan_service.event;

import com.kagimbz.common_lib.enums.customer.BalanceUpdateOperation;
import com.kagimbz.common_lib.enums.notification.NotificationEventType;
import com.kagimbz.loan_service.service.ExternalServiceClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Objects;

/**
 * Handles LoanDomainEvents AFTER the transaction has committed.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LoanDomainEventListener {

    private final ExternalServiceClient externalClient;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handle(LoanDomainEvent event) {
        log.debug("Handling post-commit event: type={}, loanId={}", event.getType(), event.getLoan().getId());

        // 1. Sync customer outstanding balance
        if (event.getBalanceOperation() != null && event.getAmount() != null) {
            try {
                if (Objects.equals(event.getBalanceOperation(), BalanceUpdateOperation.INCREASE)) {
                    externalClient.incrementCustomerBalance(event.getLoan().getCustomerId(), event.getAmount());
                } else if (Objects.equals(event.getBalanceOperation(), BalanceUpdateOperation.DECREASE)) {
                    externalClient.decrementCustomerBalance(event.getLoan().getCustomerId(), event.getAmount());
                }
            } catch (Exception e) {
                log.error("Post-commit balance sync failed: loanId={}, operation={}, error={}",
                        event.getLoan().getId(), event.getBalanceOperation(), e.getMessage());
            }
        }

        // 2. Publish Kafka notification event
        try {
            if (event.getType() != null) {
                externalClient.sendNotification(event.getLoan(), event.getCustomer(), event.getType(), event.getAmount());
            }
        } catch (Exception e) {
            log.error("Post-commit notification dispatch failed: loanId={}, error={}",
                    event.getLoan().getId(), e.getMessage());
        }
    }
}
