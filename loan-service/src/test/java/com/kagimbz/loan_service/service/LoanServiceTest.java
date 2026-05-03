package com.kagimbz.loan_service.service;

import com.kagimbz.common_lib.enums.loan.LoanInstallmentStatus;
import com.kagimbz.common_lib.enums.loan.LoanStatus;
import com.kagimbz.common_lib.enums.loan.LoanStructure;
import com.kagimbz.common_lib.enums.loan.LoanTransactionType;
import com.kagimbz.common_lib.enums.notification.NotificationChannel;
import com.kagimbz.common_lib.enums.product.FeeCalculationType;
import com.kagimbz.common_lib.enums.product.FeeType;
import com.kagimbz.common_lib.enums.product.TenureType;
import com.kagimbz.common_lib.exception.BusinessException;
import com.kagimbz.common_lib.exception.ResourceNotFoundException;
import com.kagimbz.loan_service.dto.request.CreateLoanRequest;
import com.kagimbz.loan_service.dto.request.LoanStatusUpdateRequest;
import com.kagimbz.loan_service.dto.request.RepaymentRequest;
import com.kagimbz.loan_service.dto.response.CustomerSummary;
import com.kagimbz.loan_service.dto.response.FeeSummary;
import com.kagimbz.loan_service.dto.response.LoanResponse;
import com.kagimbz.loan_service.dto.response.ProductSummary;
import com.kagimbz.loan_service.event.LoanDomainEvent;
import com.kagimbz.loan_service.model.Loan;
import com.kagimbz.loan_service.model.LoanInstallment;
import com.kagimbz.loan_service.model.LoanTransaction;
import com.kagimbz.loan_service.repository.LoanInstallmentRepository;
import com.kagimbz.loan_service.repository.LoanRepository;
import com.kagimbz.loan_service.repository.LoanTransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link LoanService}.
 *
 * All downstream service calls (product/customer/notification) are mocked
 * through {@link ExternalServiceClient} so tests are fully isolated.
 */
@ExtendWith(MockitoExtension.class)
class LoanServiceTest {

    @Mock
    private LoanRepository loanRepository;
    @Mock
    private LoanInstallmentRepository installmentRepository;
    @Mock
    private LoanTransactionRepository transactionRepository;
    @Mock
    private ExternalServiceClient externalClient;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private LoanService loanService;

    // Fixtures

    private ProductSummary mockProduct;
    private CustomerSummary mockCustomer;

    @BeforeEach
    void setUp() {
        mockProduct = ProductSummary.builder()
                .id(1L)
                .interestRate(new BigDecimal("0.05"))
                .tenureValue(30)
                .tenureType(TenureType.DAYS)
                .loanStructure(LoanStructure.LUMP_SUM)
                .minimumAmount(new BigDecimal("1000"))
                .maximumAmount(new BigDecimal("50000"))
                .consolidatedBillingEnabled(false)
                .gracePeriodDays(3)
                .fees(List.of())
                .build();

        mockCustomer = CustomerSummary.builder()
                .id(1L)
                .firstName("Alice")
                .lastName("Mwangi")
                .email("alice@example.com")
                .phoneNumber("+254700000001")
                .loanLimit(new BigDecimal("100000"))
                .currentOutstandingBalance(BigDecimal.ZERO)
                .availableLimit(new BigDecimal("100000"))
                .preferredNotificationChannel(NotificationChannel.EMAIL)
                .build();
    }

    // Create loan

    @Nested
    @DisplayName("createLoan()")
    class CreateLoan {

        @Test
        @DisplayName("should create loan in PENDING status when all validations pass")
        void shouldCreateLoan_whenValid() {
            // Arrange
            when(externalClient.getProduct(1L)).thenReturn(mockProduct);
            when(externalClient.getCustomer(1L)).thenReturn(mockCustomer);

            Loan savedLoan = buildLoan(1L, LoanStatus.PENDING, new BigDecimal("20000"));
            when(loanRepository.save(any(Loan.class))).thenReturn(savedLoan);

            doNothing().when(eventPublisher).publishEvent(any());
//            doNothing().when(externalClient).sendNotification(any(), any(), any(), any());

            CreateLoanRequest request = CreateLoanRequest.builder()
                    .customerId(1L)
                    .productId(1L)
                    .principalAmount(new BigDecimal("20000"))
                    .useConsolidatedBilling(false)
                    .build();

            // Act
            LoanResponse response = loanService.createLoan(request);

            // Assert
            assertThat(response).isNotNull();
            assertThat(response.getStatus()).isEqualTo(LoanStatus.PENDING);
            assertThat(response.getPrincipalAmount()).isEqualByComparingTo("20000");

            // Verify
            verify(loanRepository).save(any(Loan.class));
        }

        @Test
        @DisplayName("should throw ResourceNotFoundException when product does not exist")
        void shouldThrow_whenProductNotFound() {
            // Arrange
            when(externalClient.getProduct(99L)).thenReturn(null);

            CreateLoanRequest request = CreateLoanRequest.builder()
                    .customerId(1L)
                    .productId(99L)
                    .principalAmount(new BigDecimal("20000"))
                    .build();

            // Act + Assert
            assertThatThrownBy(() -> loanService.createLoan(request))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Product");
        }

        @Test
        @DisplayName("should throw ResourceNotFoundException when customer does not exist")
        void shouldThrow_whenCustomerNotFound() {
            // Arrange
            when(externalClient.getProduct(1L)).thenReturn(mockProduct);
            when(externalClient.getCustomer(99L)).thenReturn(null);

            CreateLoanRequest request = CreateLoanRequest.builder()
                    .customerId(99L)
                    .productId(1L)
                    .principalAmount(new BigDecimal("20000"))
                    .build();

            // Act + Assert
            assertThatThrownBy(() -> loanService.createLoan(request))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Customer");
        }

        @Test
        @DisplayName("should throw BusinessException when principal is below product minimum")
        void shouldThrow_whenBelowMinimum() {
            // Arrange
            when(externalClient.getProduct(1L)).thenReturn(mockProduct);
            when(externalClient.getCustomer(1L)).thenReturn(mockCustomer);

            CreateLoanRequest request = CreateLoanRequest.builder()
                    .customerId(1L)
                    .productId(1L)
                    .principalAmount(new BigDecimal("500"))   // below min of 1000
                    .build();

            // Act + Assert
            assertThatThrownBy(() -> loanService.createLoan(request))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("outside product range");
        }

        @Test
        @DisplayName("should throw BusinessException when principal exceeds product maximum")
        void shouldThrow_whenAboveMaximum() {
            // Arrange
            when(externalClient.getProduct(1L)).thenReturn(mockProduct);
            when(externalClient.getCustomer(1L)).thenReturn(mockCustomer);

            CreateLoanRequest request = CreateLoanRequest.builder()
                    .customerId(1L)
                    .productId(1L)
                    .principalAmount(new BigDecimal("100000"))  // above max of 50000
                    .build();

            // Act + Assert
            assertThatThrownBy(() -> loanService.createLoan(request))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("outside product range");
        }

        @Test
        @DisplayName("should throw BusinessException when principal exceeds customer available limit")
        void shouldThrow_whenExceedsCustomerLimit() {
            // Arrange
            mockCustomer.setLoanLimit(new BigDecimal("15000"));
            mockCustomer.setAvailableLimit(new BigDecimal("15000"));

            when(externalClient.getProduct(1L)).thenReturn(mockProduct);
            when(externalClient.getCustomer(1L)).thenReturn(mockCustomer);

            CreateLoanRequest request = CreateLoanRequest.builder()
                    .customerId(1L)
                    .productId(1L)
                    .principalAmount(new BigDecimal("20000"))  // exceeds available 15k
                    .build();

            // Act + Assert
            assertThatThrownBy(() -> loanService.createLoan(request))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("available loan limit");
        }
    }

    // Disburse loan

    @Nested
    @DisplayName("disburseLoan()")
    class DisburseLoan {

        @Test
        @DisplayName("should transition PENDING loan to ACTIVE and set disbursement date")
        void shouldDisburse_whenPending() {
            // Arrange
            Loan pendingLoan = buildLoan(1L, LoanStatus.PENDING, new BigDecimal("20000"));
            when(loanRepository.findById(1L)).thenReturn(Optional.of(pendingLoan));
            when(loanRepository.save(any(Loan.class))).thenReturn(pendingLoan);
            when(externalClient.getProduct(any())).thenReturn(mockProduct);
            when(externalClient.getCustomer(any())).thenReturn(mockCustomer);
            when(transactionRepository.save(any())).thenReturn(new LoanTransaction());

            doNothing().when(eventPublisher).publishEvent(any());
//            doNothing().when(externalClient).incrementCustomerBalance(any(), any());
//            doNothing().when(externalClient).sendNotification(any(), any(), any(), any());

            // Act
            LoanResponse response = loanService.disburseLoan(1L);

            // Assert
            assertThat(response).isNotNull();
            assertThat(response.getStatus()).isEqualTo(LoanStatus.ACTIVE);
            assertThat(pendingLoan.getDisbursementDate()).isEqualTo(LocalDate.now());
            assertThat(pendingLoan.getDueDate()).isNotNull();
        }

        @Test
        @DisplayName("should apply service fee on disbursement and increase outstanding balance")
        void shouldApplyServiceFee_onDisbursement() {
            // Arrange
            Loan loan = buildLoan(1L, LoanStatus.PENDING, new BigDecimal("20000"));

            FeeSummary fee = FeeSummary.builder()
                    .feeType(FeeType.SERVICE_FEE)
                    .calculationType(FeeCalculationType.PERCENTAGE)
                    .amount(new BigDecimal("0.03"))
                    .build();

            mockProduct.setFees(List.of(fee));

            when(loanRepository.findById(1L)).thenReturn(Optional.of(loan));
            when(loanRepository.save(any(Loan.class))).thenReturn(loan);
            when(externalClient.getProduct(any())).thenReturn(mockProduct);
            when(externalClient.getCustomer(any())).thenReturn(mockCustomer);
            when(transactionRepository.save(any(LoanTransaction.class))).thenReturn(new LoanTransaction());

            doNothing().when(eventPublisher).publishEvent(any());
//            doNothing().when(externalClient).incrementCustomerBalance(any(), any());
//            doNothing().when(externalClient).sendNotification(any(), any(), any(), any());

            // Act
            loanService.disburseLoan(1L);

            // Assert
            assertThat(loan.getTotalFeesApplied()).isEqualByComparingTo("600");   // 3% of 20000 = 600
            assertThat(loan.getOutstandingBalance()).isEqualByComparingTo("20600");

            // Verify
            verify(transactionRepository, atLeastOnce()).save(
                    argThat(tx -> tx.getTransactionType() == LoanTransactionType.FEE_APPLIED
                            && tx.getAmount().compareTo(new BigDecimal("600")) == 0
                    )
            );
        }

        @Test
        @DisplayName("should create multiple installments for INSTALLMENT loan structure")
        void shouldCreateInstallments_whenInstallmentLoan() {
            // Arrange
            Loan loan = buildLoan(1L, LoanStatus.PENDING, new BigDecimal("12000"));
            loan.setLoanStructure(LoanStructure.INSTALLMENT);
            loan.setTenureValue(3);
            loan.setTenureType(TenureType.MONTHS);

            mockProduct.setLoanStructure(LoanStructure.INSTALLMENT);
            mockProduct.setTenureValue(3);
            mockProduct.setTenureType(TenureType.MONTHS);

            when(loanRepository.findById(1L)).thenReturn(Optional.of(loan));
            when(loanRepository.save(any(Loan.class))).thenReturn(loan);
            when(externalClient.getProduct(any())).thenReturn(mockProduct);
            when(externalClient.getCustomer(any())).thenReturn(mockCustomer);
            when(transactionRepository.save(any(LoanTransaction.class))).thenReturn(new LoanTransaction());

            doNothing().when(eventPublisher).publishEvent(any());
//            doNothing().when(externalClient).incrementCustomerBalance(any(), any());
//            doNothing().when(externalClient).sendNotification(any(), any(), any(), any());

            // Act
            loanService.disburseLoan(1L);

            // Assert
            assertThat(loan.getInstallments()).hasSize(3);
            assertThat(loan.getInstallments())
                    .extracting(LoanInstallment::getInstallmentNumber)
                    .containsExactly(1, 2, 3);
            assertThat(loan.getInstallments().get(0).getDueDate())
                    .isEqualTo(loan.getDisbursementDate().plusMonths(1));
            assertThat(loan.getInstallments().get(1).getDueDate())
                    .isEqualTo(loan.getDisbursementDate().plusMonths(2));
            assertThat(loan.getInstallments().get(2).getDueDate())
                    .isEqualTo(loan.getDisbursementDate().plusMonths(3));
        }

        @Test
        @DisplayName("should throw BusinessException when disbursing a non-PENDING loan")
        void shouldThrow_whenNotPending() {
            // Arrange
            Loan activeLoan = buildLoan(1L, LoanStatus.ACTIVE, new BigDecimal("20000"));
            when(loanRepository.findById(1L)).thenReturn(Optional.of(activeLoan));

            // Act + Assert
            assertThatThrownBy(() -> loanService.disburseLoan(1L))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("Only PENDING loans can be disbursed");
        }

        @Test
        @DisplayName("should throw ResourceNotFoundException when loan does not exist")
        void shouldThrow_whenLoanNotFound() {
            // Arrange
            when(loanRepository.findById(999L)).thenReturn(Optional.empty());

            // Act + Assert
            assertThatThrownBy(() -> loanService.disburseLoan(999L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Loan");
        }
    }

    // Process repayment

    @Nested
    @DisplayName("processRepayment()")
    class ProcessRepayment {

        @Test
        @DisplayName("should reduce outstanding balance by repayment amount")
        void shouldReduceBalance_onRepayment() {
            // Arrange
            Loan activeLoan = buildLoan(1L, LoanStatus.ACTIVE, new BigDecimal("20000"));

            when(loanRepository.findById(1L)).thenReturn(Optional.of(activeLoan));
            when(loanRepository.save(any(Loan.class))).thenReturn(activeLoan);
            when(transactionRepository.save(any(LoanTransaction.class))).thenReturn(new LoanTransaction());
            when(installmentRepository.findPendingInstallments(
                    1L,
                    List.of(
                            LoanInstallmentStatus.PENDING,
                            LoanInstallmentStatus.DUE,
                            LoanInstallmentStatus.PARTIALLY_PAID,
                            LoanInstallmentStatus.OVERDUE
                    )
            )).thenReturn(List.of(buildInstallment(1L, new BigDecimal("20000"))));
            when(installmentRepository.save(any(LoanInstallment.class))).thenReturn(new LoanInstallment());

            doNothing().when(eventPublisher).publishEvent(any());
//            doNothing().when(externalClient).decrementCustomerBalance(any(), any());
//            when(externalClient.getCustomer(any())).thenReturn(mockCustomer);
//            doNothing().when(externalClient).sendNotification(any(), any(), any(), any());

            RepaymentRequest req = RepaymentRequest.builder()
                    .amount(new BigDecimal("5000"))
                    .reference("MPESA-ABC123")
                    .build();

            // Act
            loanService.processRepayment(1L, req);

            // Assert
            assertThat(activeLoan.getOutstandingBalance()).isEqualByComparingTo("15000");
            assertThat(activeLoan.getTotalRepaid()).isEqualByComparingTo("5000");
        }

        @Test
        @DisplayName("should close loan when repayment fully clears outstanding balance")
        void shouldCloseLoan_whenFullyRepaid() {
            // Arrange
            Loan activeLoan = buildLoan(1L, LoanStatus.ACTIVE, new BigDecimal("20000"));

            when(loanRepository.findById(1L)).thenReturn(Optional.of(activeLoan));
            when(loanRepository.save(any(Loan.class))).thenReturn(activeLoan);
            when(transactionRepository.save(any(LoanTransaction.class))).thenReturn(new LoanTransaction());
            when(installmentRepository.findPendingInstallments(
                    1L,
                    List.of(
                            LoanInstallmentStatus.PENDING,
                            LoanInstallmentStatus.DUE,
                            LoanInstallmentStatus.PARTIALLY_PAID,
                            LoanInstallmentStatus.OVERDUE
                    ))
            ).thenReturn(List.of(buildInstallment(1L, new BigDecimal("20000"))));
            when(installmentRepository.save(any(LoanInstallment.class))).thenReturn(new LoanInstallment());

            doNothing().when(eventPublisher).publishEvent(any());
//            doNothing().when(externalClient).decrementCustomerBalance(any(), any());
//            when(externalClient.getCustomer(any())).thenReturn(mockCustomer);
//            doNothing().when(externalClient).sendNotification(any(), any(), any(), any());

            RepaymentRequest req = RepaymentRequest.builder()
                    .amount(new BigDecimal("20000"))
                    .build();

            // Act
            LoanResponse response = loanService.processRepayment(1L, req);

            // Assert
            assertThat(response).isNotNull();
            assertThat(response.getStatus()).isEqualTo(LoanStatus.CLOSED);
            assertThat(activeLoan.getOutstandingBalance()).isEqualByComparingTo("0");
        }

        @Test
        @DisplayName("should throw BusinessException when repayment exceeds outstanding balance")
        void shouldThrow_whenRepaymentExceedsBalance() {
            // Arrange
            Loan activeLoan = buildLoan(1L, LoanStatus.ACTIVE, new BigDecimal("5000"));

            when(loanRepository.findById(1L)).thenReturn(Optional.of(activeLoan));

            RepaymentRequest req = RepaymentRequest.builder()
                    .amount(new BigDecimal("9000"))  // exceeds outstanding 5000
                    .build();

            // Act + Assert
            assertThatThrownBy(() -> loanService.processRepayment(1L, req))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("exceeds outstanding balance");
        }

        @Test
        @DisplayName("should throw BusinessException when repaying a CLOSED loan")
        void shouldThrow_whenLoanAlreadyClosed() {
            // Arrange
            Loan closedLoan = buildLoan(1L, LoanStatus.CLOSED, BigDecimal.ZERO);

            when(loanRepository.findById(1L)).thenReturn(Optional.of(closedLoan));

            RepaymentRequest req = RepaymentRequest.builder()
                    .amount(new BigDecimal("1000"))
                    .build();

            // Act + Assert
            assertThatThrownBy(() -> loanService.processRepayment(1L, req))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("Cannot repay a loan in status: CLOSED");
        }
    }

    // Cancel loan

    @Nested
    @DisplayName("cancelLoan()")
    class CancelLoan {

        @Test
        @DisplayName("should cancel a PENDING loan without balance adjustment")
        void shouldCancel_whenPending() {
            // Arrange
            Loan pendingLoan = buildLoan(1L, LoanStatus.PENDING, new BigDecimal("20000"));
            pendingLoan.setDisbursementDate(null);

            when(loanRepository.findById(1L)).thenReturn(Optional.of(pendingLoan));
            when(loanRepository.save(any(Loan.class))).thenReturn(pendingLoan);

            LoanStatusUpdateRequest req = LoanStatusUpdateRequest.builder()
                    .reason("Customer requested cancellation")
                    .build();

            // Act
            LoanResponse response = loanService.cancelLoan(1L, req);

            // Assert
            assertThat(response).isNotNull();
            assertThat(response.getStatus()).isEqualTo(LoanStatus.CANCELLED);

            // Verify
            verify(eventPublisher, never()).publishEvent(any());
            verify(externalClient, never()).decrementCustomerBalance(any(), any());
        }

        @Test
        @DisplayName("should cancel an ACTIVE loan within grace period")
        void shouldCancel_withinGracePeriod() {
            // Arrange
            Loan activeLoan = buildLoan(1L, LoanStatus.ACTIVE, new BigDecimal("20000"));
            activeLoan.setDisbursementDate(LocalDate.now());   // disbursed today
            activeLoan.setGracePeriodDays(3);                  // 3-day grace period

            when(loanRepository.findById(1L)).thenReturn(Optional.of(activeLoan));
            when(loanRepository.save(any(Loan.class))).thenReturn(activeLoan);

            doNothing().when(eventPublisher).publishEvent(any());
//            doNothing().when(externalClient).decrementCustomerBalance(any(), any());

            LoanStatusUpdateRequest req = LoanStatusUpdateRequest.builder()
                    .reason("Changed mind")
                    .build();

            // Act
            LoanResponse response = loanService.cancelLoan(1L, req);

            // Assert
            assertThat(response).isNotNull();
            assertThat(response.getStatus()).isEqualTo(LoanStatus.CANCELLED);

            // Verify
            verify(eventPublisher).publishEvent(any(LoanDomainEvent.class));
        }

        @Test
        @DisplayName("should throw BusinessException when cancelling after grace period expires")
        void shouldThrow_whenGracePeriodExpired() {
            // Arrange
            Loan activeLoan = buildLoan(1L, LoanStatus.ACTIVE, new BigDecimal("20000"));
            activeLoan.setDisbursementDate(LocalDate.now().minusDays(10)); // disbursed 10 days ago
            activeLoan.setGracePeriodDays(3);                                            // 3-day grace period

            when(loanRepository.findById(1L)).thenReturn(Optional.of(activeLoan));

            LoanStatusUpdateRequest req = LoanStatusUpdateRequest.builder()
                    .reason("Late")
                    .build();

            // Act + Assert
            assertThatThrownBy(() -> loanService.cancelLoan(1L, req))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("Grace period expired");
        }

        @Test
        @DisplayName("should throw BusinessException when cancelling a CLOSED loan")
        void shouldThrow_whenAlreadyClosed() {
            // Arrange
            Loan closedLoan = buildLoan(1L, LoanStatus.CLOSED, BigDecimal.ZERO);

            when(loanRepository.findById(1L)).thenReturn(Optional.of(closedLoan));

            LoanStatusUpdateRequest req = LoanStatusUpdateRequest.builder()
                    .reason("Test")
                    .build();

            // Act + Assert
            assertThatThrownBy(() -> loanService.cancelLoan(1L, req))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("Only PENDING or ACTIVE loans can be cancelled");
        }
    }

    // Write off loan

    @Nested
    @DisplayName("writeOffLoan()")
    class WriteOffLoan {

        @Test
        @DisplayName("should write off an OVERDUE loan and zero its balance")
        void shouldWriteOff_whenOverdue() {
            // Arrange
            Loan overdueLoan = buildLoan(1L, LoanStatus.OVERDUE, new BigDecimal("15000"));

            when(loanRepository.findById(1L)).thenReturn(Optional.of(overdueLoan));
            when(loanRepository.save(any(Loan.class))).thenReturn(overdueLoan);
            when(transactionRepository.save(any(LoanTransaction.class))).thenReturn(new LoanTransaction());

            doNothing().when(eventPublisher).publishEvent(any());
//            doNothing().when(externalClient).decrementCustomerBalance(any(), any());
//            when(externalClient.getCustomer(any())).thenReturn(mockCustomer);
//            doNothing().when(externalClient).sendNotification(any(), any(), any(), any());

            LoanStatusUpdateRequest req = LoanStatusUpdateRequest.builder()
                    .reason("Uncollectable debt")
                    .build();

            // Act
            LoanResponse response = loanService.writeOffLoan(1L, req);

            // Assert
            assertThat(response).isNotNull();
            assertThat(response.getStatus()).isEqualTo(LoanStatus.WRITTEN_OFF);
            assertThat(overdueLoan.getOutstandingBalance()).isEqualByComparingTo("0");

            // Verify
            verify(eventPublisher).publishEvent(any(LoanDomainEvent.class));
        }

        @Test
        @DisplayName("should throw BusinessException when writing off a non-OVERDUE loan")
        void shouldThrow_whenNotOverdue() {
            // Arrange
            Loan activeLoan = buildLoan(1L, LoanStatus.ACTIVE, new BigDecimal("20000"));

            when(loanRepository.findById(1L)).thenReturn(Optional.of(activeLoan));

            LoanStatusUpdateRequest req = LoanStatusUpdateRequest.builder()
                    .reason("Test")
                    .build();

            // Act + Assert
            assertThatThrownBy(() -> loanService.writeOffLoan(1L, req))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("Only OVERDUE loans can be written off");
        }
    }

    // Get loans by customer

    @Nested
    @DisplayName("getLoansByCustomer()")
    class GetLoansByCustomer {

        @Test
        @DisplayName("should return all loans for a given customer ID")
        void shouldReturnLoans() {
            // Arrange
            List<Loan> loans = List.of(
                    buildLoan(1L, LoanStatus.ACTIVE, new BigDecimal("10000")),
                    buildLoan(2L, LoanStatus.CLOSED, new BigDecimal("5000"))
            );
            when(loanRepository.findByCustomerId(1L)).thenReturn(loans);

            // Act
            List<LoanResponse> responses = loanService.getLoansByCustomer(1L);

            // Assert
            assertThat(responses).hasSize(2);
            assertThat(responses)
                    .extracting(LoanResponse::getStatus)
                    .containsExactlyInAnyOrder(LoanStatus.ACTIVE, LoanStatus.CLOSED);
        }

        @Test
        @DisplayName("should return empty list when customer has no loans")
        void shouldReturnEmpty_whenNoLoans() {
            // Arrange
            when(loanRepository.findByCustomerId(1L)).thenReturn(List.of());

            // Act
            List<LoanResponse> responses = loanService.getLoansByCustomer(1L);

            // Assert
            assertThat(responses).isEmpty();
        }
    }

    // Helpers builders

    private Loan buildLoan(Long id, LoanStatus status, BigDecimal principal) {
        return Loan.builder()
                .id(id)
                .customerId(1L)
                .productId(1L)
                .principalAmount(principal)
                .outstandingBalance(principal)
                .totalFeesApplied(BigDecimal.ZERO)
                .totalRepaid(BigDecimal.ZERO)
                .interestRate(new BigDecimal("0.05"))
                .tenureValue(30)
                .tenureType(TenureType.DAYS)
                .loanStructure(LoanStructure.LUMP_SUM)
                .gracePeriodDays(3)
                .status(status)
                .installments(new ArrayList<>())
                .build();
    }

    private LoanInstallment buildInstallment(Long id, BigDecimal amount) {
        LoanInstallment inst = new LoanInstallment();
        inst.setId(id);
        inst.setInstallmentNumber(1);
        inst.setPrincipalAmount(amount);
        inst.setInterestAmount(BigDecimal.ZERO);
        inst.setFeesAmount(BigDecimal.ZERO);
        inst.setTotalDueAmount(amount);
        inst.setAmountPaid(BigDecimal.ZERO);
        inst.setDueDate(LocalDate.now().plusDays(30));
        inst.setStatus(LoanInstallmentStatus.PENDING);
        return inst;
    }
}
