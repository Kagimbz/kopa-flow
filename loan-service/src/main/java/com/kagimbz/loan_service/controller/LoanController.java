package com.kagimbz.loan_service.controller;

import com.kagimbz.common_lib.dto.ApiResponse;
import com.kagimbz.loan_service.dto.request.CreateLoanRequest;
import com.kagimbz.loan_service.dto.request.LoanStatusUpdateRequest;
import com.kagimbz.loan_service.dto.request.RepaymentRequest;
import com.kagimbz.loan_service.dto.response.LoanResponse;
import com.kagimbz.loan_service.dto.response.TransactionResponse;
import com.kagimbz.loan_service.service.LoanService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for loan lifecycle management.
 * Base path: /api/v1/loans
 */
@RestController
@RequestMapping("/api/v1/loans")
@RequiredArgsConstructor
public class LoanController {

    private final LoanService loanService;

    /**
     * POST /api/v1/loans
     * Creates a loan record in PENDING state.
     *
     * @param request validated loan request
     * @return 201 Created with the persisted loan
     */
    @PostMapping
    public ResponseEntity<ApiResponse<LoanResponse>> createLoan(@Valid @RequestBody CreateLoanRequest request) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success("Loan created successfully", loanService.createLoan(request)));
    }

    /**
     * POST /api/v1/loans/{id}/disburse
     * Transitions a PENDING loan to ACTIVE, applies the origination service fee,
     * sets disbursement date, due date and builds repayment schedule.
     */
    @PostMapping("/{id}/disburse")
    public ResponseEntity<ApiResponse<LoanResponse>> disburseLoan(@PathVariable Long id) {
        return ResponseEntity.ok(
                ApiResponse.success("Loan disbursed successfully", loanService.disburseLoan(id))
        );
    }

    /**
     * POST /api/v1/loans/{id}/repayments
     * Allocates a payment to the oldest outstanding installment(s).
     */
    @PostMapping("/{id}/repayments")
    public ResponseEntity<ApiResponse<LoanResponse>> processRepayment(
            @PathVariable Long id,
            @Valid @RequestBody RepaymentRequest request
    ) {
        return ResponseEntity.ok(
                ApiResponse.success("Repayment processed successfully", loanService.processRepayment(id, request))
        );
    }

    /**
     * POST /api/v1/loans/{id}/cancel
     * Cancels PENDING and ACTIVE loans before grace period expires.
     */
    @PostMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<LoanResponse>> cancelLoan(
            @PathVariable Long id,
            @Valid @RequestBody LoanStatusUpdateRequest request
    ) {
        return ResponseEntity.ok(
                ApiResponse.success("Loan cancelled", loanService.cancelLoan(id, request))
        );
    }

    /**
     * POST /api/v1/loans/{id}/write-off
     * Writes off OVERDUE loans.
     */
    @PostMapping("/{id}/write-off")
    public ResponseEntity<ApiResponse<LoanResponse>> writeOffLoan(
            @PathVariable Long id,
            @Valid @RequestBody LoanStatusUpdateRequest request
    ) {
        return ResponseEntity.ok(
                ApiResponse.success("Loan written off", loanService.writeOffLoan(id, request))
        );
    }

    /**
     * GET /api/v1/loans/{id}
     * Retrieve a single loan by its id.
     */
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<LoanResponse>> getLoan(@PathVariable Long id) {
        return ResponseEntity.ok(
                ApiResponse.success("Loan retrieved", loanService.getLoanById(id))
        );
    }

    /**
     * GET /api/v1/loans/customer/{customerId}
     * Retrieve loans belonging to the customer with the provided customerId.
     */
    @GetMapping("/customer/{customerId}")
    public ResponseEntity<ApiResponse<List<LoanResponse>>> getLoansByCustomer(@PathVariable Long customerId) {
        return ResponseEntity.ok(
                ApiResponse.success("Loans retrieved", loanService.getLoansByCustomer(customerId))
        );
    }

    /**
     * GET /api/v1/loans/{id}/transactions
     * Retrieve the transactions for a given loan.
     */
    @GetMapping("/{id}/transactions")
    public ResponseEntity<ApiResponse<List<TransactionResponse>>> getTransactions(@PathVariable Long id) {
        return ResponseEntity.ok(
                ApiResponse.success("Transactions retrieved", loanService.getLoanTransactions(id))
        );
    }
}
