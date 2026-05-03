package com.kagimbz.customer_service.service;

import com.kagimbz.common_lib.enums.customer.BalanceUpdateOperation;
import com.kagimbz.common_lib.exception.BusinessException;
import com.kagimbz.common_lib.exception.ResourceNotFoundException;
import com.kagimbz.customer_service.dto.request.CreateCustomerRequest;
import com.kagimbz.customer_service.dto.request.UpdateBalanceRequest;
import com.kagimbz.customer_service.dto.request.UpdateLoanLimitRequest;
import com.kagimbz.customer_service.dto.response.CustomerResponse;
import com.kagimbz.customer_service.model.Customer;
import com.kagimbz.customer_service.repository.CustomerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Business logic for customer profile management.
 *
 * Key responsibilities:
 * 1. Uniqueness enforcement (email, phone, national ID).
 * 2. Loan limit management - adjusted via API.
 * 3. Outstanding balance tracking - the loan-service calls the
 *    internal balance endpoint on every disbursement/repayment.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CustomerService {

    private final CustomerRepository customerRepository;

    // Create

    /**
     * Registers a new customer.
     * Validates that the email, phone and national ID are unique before persisting.
     */
    @Transactional
    public CustomerResponse createCustomer(CreateCustomerRequest request) {
        // Uniqueness guards
        if (customerRepository.existsByEmail(request.getEmail())) {
            throw new BusinessException("Email already registered: " + request.getEmail());
        }
        if (customerRepository.existsByNationalId(request.getNationalId())) {
            throw new BusinessException("National ID already registered: " + request.getNationalId());
        }
        if (customerRepository.existsByPhoneNumber(request.getPhoneNumber())) {
            throw new BusinessException("Phone number already registered: " + request.getPhoneNumber());
        }

        Customer customer = Customer.builder()
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .email(request.getEmail())
                .phoneNumber(request.getPhoneNumber())
                .dateOfBirth(request.getDateOfBirth())
                .nationalId(request.getNationalId())
                .addressLine1(request.getAddressLine1())
                .addressLine2(request.getAddressLine2())
                .city(request.getCity())
                .country(request.getCountry())
                .preferredNotificationChannel(request.getPreferredNotificationChannel())
                .loanLimit(BigDecimal.ZERO)
                .currentOutstandingBalance(BigDecimal.ZERO)
                .creditScore(500)
                .active(true)
                .build();

        Customer saved = customerRepository.save(customer);
        log.info("Created customer id={}, email={}", saved.getId(), saved.getEmail());
        return mapToResponse(saved);
    }

    // Read

    @Transactional(readOnly = true)
    public CustomerResponse getCustomerById(Long id) {
        return mapToResponse(findOrThrow(id));
    }

    @Transactional(readOnly = true)
    public List<CustomerResponse> getAllActiveCustomers() {
        return customerRepository.findByActiveTrue().stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<CustomerResponse> getAllCustomers() {
        return customerRepository.findAll() .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    // Update

    /** Full replacement customer update */
    @Transactional
    public CustomerResponse updateCustomer(Long id, CreateCustomerRequest request) {
        Customer customer = findOrThrow(id);

        // Allow changing email only if it's not taken by another customer
        if (!customer.getEmail().equals(request.getEmail()) && customerRepository.existsByEmail(request.getEmail())) {
            throw new BusinessException("Email already in use: " + request.getEmail());
        }

        if (!customer.getNationalId().equals(request.getNationalId()) && customerRepository.existsByNationalId(request.getNationalId())) {
            throw new BusinessException("National Id already in use: " + request.getNationalId());
        }

        if (!customer.getPhoneNumber().equals(request.getPhoneNumber()) && customerRepository.existsByPhoneNumber(request.getPhoneNumber())) {
            throw new BusinessException("Phone number already in use: " + request.getPhoneNumber());
        }

        customer.setFirstName(request.getFirstName());
        customer.setLastName(request.getLastName());
        customer.setEmail(request.getEmail());
        customer.setPhoneNumber(request.getPhoneNumber());
        customer.setDateOfBirth(request.getDateOfBirth());
        customer.setNationalId(request.getNationalId());
        customer.setAddressLine1(request.getAddressLine1());
        customer.setAddressLine2(request.getAddressLine2());
        customer.setCity(request.getCity());
        customer.setCountry(request.getCountry());
        customer.setPreferredNotificationChannel(request.getPreferredNotificationChannel());

        return mapToResponse(customerRepository.save(customer));
    }

    /** Adjusts the customer's loan limit. */
    @Transactional
    public CustomerResponse updateLoanLimit(Long id, UpdateLoanLimitRequest request) {
        Customer customer = findOrThrow(id);

        // Enforce that the new limit is not below the current outstanding balance
        if (request.getLoanLimit().compareTo(customer.getCurrentOutstandingBalance()) < 0) {
            throw new BusinessException(
                    "New loan limit (" + request.getLoanLimit() + ") cannot be less than " +
                            "current outstanding balance (" + customer.getCurrentOutstandingBalance() + ")");
        }

        log.info("Updating loan limit for customer id={}: {} -> {}",
                id, customer.getLoanLimit(), request.getLoanLimit());
        customer.setLoanLimit(request.getLoanLimit());
        return mapToResponse(customerRepository.save(customer));
    }

    /** Internal endpoint called by the loan-service to keep outstanding balance in sync. */
    @Transactional
    public CustomerResponse updateOutstandingBalance(Long id, UpdateBalanceRequest request) {
        Customer customer = findOrThrow(id);
        BigDecimal amount = request.getAmount().abs();

        if (Objects.equals(request.getOperation(), BalanceUpdateOperation.INCREASE)) {
            // Disbursement: check the increase won't breach the limit
            BigDecimal newBalance = customer.getCurrentOutstandingBalance().add(amount);
            if (newBalance.compareTo(customer.getLoanLimit()) > 0) {
                throw new BusinessException("Disbursement would exceed customer loan limit");
            }
            customer.setCurrentOutstandingBalance(newBalance);
        } else if (Objects.equals(request.getOperation(), BalanceUpdateOperation.DECREASE)) {
            // Repayment: never let balance go below zero
            BigDecimal newBalance = customer.getCurrentOutstandingBalance().subtract(amount);
            customer.setCurrentOutstandingBalance(newBalance.max(BigDecimal.ZERO));
        } else {
            throw new BusinessException("Operation must be INCREASE or DECREASE");
        }

        return mapToResponse(customerRepository.save(customer));
    }

    // Deactivate

    /** Soft-delete. */
    @Transactional
    public void deactivateCustomer(Long id) {
        Customer customer = findOrThrow(id);
        customer.setActive(false);
        customerRepository.save(customer);
        log.info("Deactivated customer id={}", id);
    }


    // Helper methods

    private Customer findOrThrow(Long id) {
        return customerRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Customer", id));
    }

    public CustomerResponse mapToResponse(Customer c) {
        return CustomerResponse.builder()
                .id(c.getId())
                .firstName(c.getFirstName())
                .lastName(c.getLastName())
                .email(c.getEmail())
                .phoneNumber(c.getPhoneNumber())
                .dateOfBirth(c.getDateOfBirth())
                .nationalId(c.getNationalId())
                .addressLine1(c.getAddressLine1())
                .addressLine2(c.getAddressLine2())
                .city(c.getCity())
                .country(c.getCountry())
                .loanLimit(c.getLoanLimit())
                .currentOutstandingBalance(c.getCurrentOutstandingBalance())
                .availableLimit(c.getAvailableLimit())
                .creditScore(c.getCreditScore())
                .preferredNotificationChannel(c.getPreferredNotificationChannel())
                .active(c.getActive())
                .createdAt(c.getCreatedAt())
                .updatedAt(c.getUpdatedAt())
                .build();
    }
}
