package com.kagimbz.customer_service.controller;

import com.kagimbz.common_lib.dto.ApiResponse;
import com.kagimbz.customer_service.dto.request.CreateCustomerRequest;
import com.kagimbz.customer_service.dto.request.UpdateBalanceRequest;
import com.kagimbz.customer_service.dto.request.UpdateLoanLimitRequest;
import com.kagimbz.customer_service.dto.response.CustomerResponse;
import com.kagimbz.customer_service.service.CustomerService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for customer profile management.
 * Base path: /api/v1/customers
 */
@RestController
@RequestMapping("/api/v1/customers")
@RequiredArgsConstructor
public class CustomerController {

    private final CustomerService customerService;

    /**
     * POST /api/v1/customers
     * Create a new customer.
     *
     * @param request validated customer request
     * @return 201 Created with the persisted customer
     */
    @PostMapping
    public ResponseEntity<ApiResponse<CustomerResponse>> createCustomer(@Valid @RequestBody CreateCustomerRequest request) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success("Customer created successfully", customerService.createCustomer(request)));
    }

    /**
     * GET /api/v1/customers
     * List all active customers.
     */
    @GetMapping
    public ResponseEntity<ApiResponse<List<CustomerResponse>>> getAllActiveCustomers() {
        return ResponseEntity.ok(
                ApiResponse.success("Active customers retrieved", customerService.getAllActiveCustomers())
        );
    }

    /**
     * GET /api/v1/customers/all
     * List all customers including inactive ones.
     */
    @GetMapping("/all")
    public ResponseEntity<ApiResponse<List<CustomerResponse>>> getAllCustomers() {
        return ResponseEntity.ok(
                ApiResponse.success("All customers retrieved", customerService.getAllCustomers())
        );
    }

    /**
     * GET /api/v1/customers/{id}
     * Retrieve a single customer by their id.
     */
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<CustomerResponse>> getCustomer(@PathVariable Long id) {
        return ResponseEntity.ok(
                ApiResponse.success("Customer retrieved", customerService.getCustomerById(id))
        );
    }

    /**
     * PUT /api/v1/customers/{id}
     * Full replacement update of a customer.
     */
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<CustomerResponse>> updateCustomer(
            @PathVariable Long id,
            @Valid @RequestBody CreateCustomerRequest request
    ) {
        return ResponseEntity.ok(
                ApiResponse.success("Customer updated successfully", customerService.updateCustomer(id, request))
        );
    }

    /**
     * PATCH /api/v1/customers/{id}/loan-limit
     * Adjust the customer's maximum loan limit.
     */
    @PatchMapping("/{id}/loan-limit")
    public ResponseEntity<ApiResponse<CustomerResponse>> updateLoanLimit(
            @PathVariable Long id,
            @Valid @RequestBody UpdateLoanLimitRequest request
    ) {
        return ResponseEntity.ok(
                ApiResponse.success("Loan limit updated successfully", customerService.updateLoanLimit(id, request))
        );
    }

    /**
     * PATCH /api/v1/customers/{id}/balance
     * Called by loan-service after disbursement or repayment
     * to update customer's outstanding balance.
     */
    @PatchMapping("/{id}/balance")
    public ResponseEntity<ApiResponse<CustomerResponse>> updateBalance(
            @PathVariable Long id,
            @Valid @RequestBody UpdateBalanceRequest request
    ) {
        return ResponseEntity.ok(
                ApiResponse.success("Balance updated successfully", customerService.updateOutstandingBalance(id, request))
        );
    }

    /**
     * DELETE /api/v1/customers/{id}
     * Soft-delete: marks the customer inactive.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deactivateCustomer(@PathVariable Long id) {
        customerService.deactivateCustomer(id);
        return ResponseEntity.ok(ApiResponse.success("Customer deactivated successfully"));
    }
}
