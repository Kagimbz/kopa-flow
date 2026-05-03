package com.kagimbz.loan_service.service;

import com.kagimbz.common_lib.dto.ApiResponse;
import com.kagimbz.common_lib.enums.customer.BalanceUpdateOperation;
import com.kagimbz.common_lib.enums.notification.NotificationEventType;
import com.kagimbz.common_lib.event.LoanNotificationEvent;
import com.kagimbz.loan_service.dto.request.UpdateBalanceRequest;
import com.kagimbz.loan_service.dto.response.CustomerSummary;
import com.kagimbz.loan_service.dto.response.ProductSummary;
import com.kagimbz.loan_service.model.Loan;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/**
 * Encapsulates all synchronous HTTP calls from loan-service to other services
 * and event-driven notifications to notification-service
 */
@Slf4j
@Service
public class ExternalServiceClient {

    private final WebClient productClient;
    private final WebClient customerClient;
    private final KafkaTemplate<String, LoanNotificationEvent> kafkaTemplate;

    @Value("${kopa-flow.kafka.topic:loan-events}")
    private String loanEventsTopic;

    public ExternalServiceClient(
            @Qualifier("productServiceClient") WebClient productClient,
            @Qualifier("customerServiceClient") WebClient customerClient,
            KafkaTemplate<String, LoanNotificationEvent> kafkaTemplate) {
        this.productClient = productClient;
        this.customerClient = customerClient;
        this.kafkaTemplate = kafkaTemplate;
    }

    // Product service

    /**
     * Fetches a product by ID. Returns null if the product is not
     * found or if any exception is encountered.
     */
    @CircuitBreaker(name = "product-service", fallbackMethod = "getProductFallback")
    public ProductSummary getProduct(Long productId) {
        try {
            ApiResponse<ProductSummary> response = productClient.get()
                    .uri("/api/v1/products/{id}", productId)
                    .retrieve()
                    .bodyToMono(new ParameterizedTypeReference<ApiResponse<ProductSummary>>() {})
                    .block();
            return response != null ? response.getData() : null;
        } catch (WebClientResponseException.NotFound e) {
            log.warn("Product not found: id={}", productId);
            return null;
        } catch (Exception e) {
            log.error("Failed to fetch product id={}: {}", productId, e.getMessage());
            throw e;
        }
    }

    private ProductSummary getProductFallback(Long productId, Throwable t) {
        log.warn("Circuit breaker OPEN for product-service: productId={}, reason={}",
                productId, t.getMessage()
        );
        return null;
    }


    // Customer service

    /**
     * Fetches a customer by ID. Returns null if the customer is not
     * found or if any exception is encountered.
     */
    @CircuitBreaker(name = "customer-service", fallbackMethod = "getCustomerFallback")
    public CustomerSummary getCustomer(Long customerId) {
        try {
            ApiResponse<CustomerSummary> response = customerClient.get()
                    .uri("/api/v1/customers/{id}", customerId)
                    .retrieve()
                    .bodyToMono(new ParameterizedTypeReference<ApiResponse<CustomerSummary>>() {})
                    .block();
            return response != null ? response.getData() : null;
        } catch (WebClientResponseException.NotFound e) {
            log.warn("Customer not found: id={}", customerId);
            return null;
        } catch (Exception e) {
            log.error("Failed to fetch customer id={}: {}", customerId, e.getMessage());
            throw e;
        }
    }

    private CustomerSummary getCustomerFallback(Long customerId, Throwable t) {
        log.warn("Circuit breaker OPEN for customer-service: customerId={}, reason={}",
                customerId, t.getMessage()
        );
        return null;
    }

    /** Called after disbursement - increases customer's outstanding balance. */
    public void incrementCustomerBalance(Long customerId, BigDecimal amount) {
        updateCustomerBalance(customerId, amount, BalanceUpdateOperation.INCREASE);
    }

    /** Called after repayment or cancellation - decreases customer's outstanding balance. */
    public void decrementCustomerBalance(Long customerId, BigDecimal amount) {
        updateCustomerBalance(customerId, amount, BalanceUpdateOperation.DECREASE);
    }

    @CircuitBreaker(name = "customer-service", fallbackMethod = "updateBalanceFallback")
    private void updateCustomerBalance(Long customerId, BigDecimal amount, BalanceUpdateOperation operation) {
        try {
            customerClient.patch()
                    .uri("/api/v1/customers/{id}/balance", customerId)
                    .bodyValue(new UpdateBalanceRequest(amount, operation))
                    .retrieve()
                    .bodyToMono(Void.class)
                    .block();
        } catch (Exception e) {
            log.error("Failed to update customer balance: customerId={}, operation={}, error={}",
                    customerId, operation, e.getMessage()
            );
            throw e;
        }
    }

    private void updateBalanceFallback(Long customerId, BigDecimal amount, BalanceUpdateOperation operation, Throwable t) {
        log.error("Circuit breaker OPEN - balance update skipped: customerId={}, operation={}, reason={}",
                customerId, operation, t.getMessage()
        );
    }


    // Notification service

    /**
     * Dispatches an event-driven notification.
     */
    public void sendNotification(
            Loan loan,
            CustomerSummary customer,
            NotificationEventType eventType,
            BigDecimal amount
    ) {
        if (customer == null) {
            log.warn("Skipping notification - customer not found for loan id={}", loan.getId());
            return;
        }

        try {
            Map<String, String> vars = getTemplateVariables(loan, customer, amount);

            LoanNotificationEvent event = LoanNotificationEvent.builder()
                    .loanId(loan.getId())
                    .customerId(customer.getId())
                    .customerEmail(customer.getEmail())
                    .customerPhone(customer.getPhoneNumber())
                    .eventType(eventType)
                    .amount(amount)
                    .dueDate(loan.getDueDate())
                    .templateVariables(vars)
                    .build();

            /*
             Use loanId as the message key to guarantee ordered delivery
             of all events for the same loan to the same partition
            */
            kafkaTemplate.send(loanEventsTopic, String.valueOf(loan.getId()), event);

            log.info("Notification event published to Kafka: topic={}, eventType={}, loanId={}",
                    loanEventsTopic, eventType, loan.getId()
            );

        } catch (Exception e) {
            log.warn("Failed to publish notification event to Kafka: eventType={}, error={}",
                    eventType, e.getMessage()
            );
        }
    }

    private static Map<String, String> getTemplateVariables(Loan loan, CustomerSummary customer, BigDecimal amount) {
        Map<String, String> vars = new HashMap<>();
        vars.put("loanId", String.valueOf(loan.getId()));
        vars.put("customerName", customer.getFirstName() + " " + customer.getLastName());
        vars.put("principalAmount", loan.getPrincipalAmount().toString());
        vars.put("outstandingBalance", loan.getOutstandingBalance().toString());
        vars.put("preferredChannel", customer.getPreferredNotificationChannel().toString());
        if (loan.getDueDate() != null) vars.put("dueDate", loan.getDueDate().toString());
        if (amount != null) vars.put("amount", amount.toString());
        return vars;
    }
}
