package com.kagimbz.customer_service.service;

import com.kagimbz.common_lib.enums.customer.BalanceUpdateOperation;
import com.kagimbz.common_lib.enums.notification.NotificationChannel;
import com.kagimbz.common_lib.exception.BusinessException;
import com.kagimbz.common_lib.exception.ResourceNotFoundException;
import com.kagimbz.customer_service.dto.request.CreateCustomerRequest;
import com.kagimbz.customer_service.dto.request.UpdateBalanceRequest;
import com.kagimbz.customer_service.dto.request.UpdateLoanLimitRequest;
import com.kagimbz.customer_service.dto.response.CustomerResponse;
import com.kagimbz.customer_service.model.Customer;
import com.kagimbz.customer_service.repository.CustomerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link CustomerService}.
 *
 * Key scenarios covered:
 * - Uniqueness guards (email, phone, national ID)
 * - Loan limit adjustments and validation
 * - Outstanding balance INCREASE / DECREASE operations
 * - Deactivation and not-found paths
 */
@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {

    // Test doubles

    @Mock
    private CustomerRepository customerRepository;

    @InjectMocks
    private CustomerService customerService;

    // Fixtures

    private CreateCustomerRequest validRequest;

    @BeforeEach
    void setUp() {
        validRequest = CreateCustomerRequest.builder()
                .firstName("Alice")
                .lastName("Mwangi")
                .email("alice@example.com")
                .phoneNumber("+254700000001")
                .dateOfBirth(LocalDate.of(1990, 5, 15))
                .nationalId("KE-001-1990")
                .city("Nairobi")
                .country("Kenya")
                .preferredNotificationChannel(NotificationChannel.EMAIL)
                .build();
    }

    // Create customer

    @Nested
    @DisplayName("createCustomer()")
    class CreateCustomer {

        @Test
        @DisplayName("should create customer successfully when all fields are unique")
        void shouldCreateCustomer_whenUnique() {
            // Arrange
            when(customerRepository.existsByEmail(anyString())).thenReturn(false);
            when(customerRepository.existsByNationalId(anyString())).thenReturn(false);
            when(customerRepository.existsByPhoneNumber(anyString())).thenReturn(false);

            Customer saved = buildCustomer(1L, "alice@example.com");
            when(customerRepository.save(any(Customer.class))).thenReturn(saved);

            // Act
            CustomerResponse response = customerService.createCustomer(validRequest);

            // Assert
            assertThat(response).isNotNull();
            assertThat(response.getId()).isEqualTo(1L);
            assertThat(response.getEmail()).isEqualTo("alice@example.com");

            // Verify
            verify(customerRepository).save(any(Customer.class));
        }

        @Test
        @DisplayName("should throw BusinessException when email is already registered")
        void shouldThrow_whenEmailTaken() {
            // Arrange
            when(customerRepository.existsByEmail("alice@example.com")).thenReturn(true);

            // Act + Assert
            assertThatThrownBy(() -> customerService.createCustomer(validRequest))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("Email already registered");

            // Verify
            verify(customerRepository, never()).save(any(Customer.class));
        }

        @Test
        @DisplayName("should throw BusinessException when national ID is already registered")
        void shouldThrow_whenNationalIdTaken() {
            // Arrange
            when(customerRepository.existsByEmail(anyString())).thenReturn(false);
            when(customerRepository.existsByNationalId("KE-001-1990")).thenReturn(true);

            // Act + Assert
            assertThatThrownBy(() -> customerService.createCustomer(validRequest))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("National ID already registered");
        }

        @Test
        @DisplayName("should throw BusinessException when phone number is already registered")
        void shouldThrow_whenPhoneTaken() {
            // Arrange
            when(customerRepository.existsByEmail(anyString())).thenReturn(false);
            when(customerRepository.existsByNationalId(anyString())).thenReturn(false);
            when(customerRepository.existsByPhoneNumber("+254700000001")).thenReturn(true);

            // Act + Assert
            assertThatThrownBy(() -> customerService.createCustomer(validRequest))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("Phone number already registered");
        }
    }

    // Get customer by id

    @Nested
    @DisplayName("getCustomerById()")
    class GetCustomerById {

        @Test
        @DisplayName("should return customer when found")
        void shouldReturnCustomer_whenFound() {
            // Arrange
            Customer customer = buildCustomer(1L, "alice@example.com");
            when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));

            // Act
            CustomerResponse response = customerService.getCustomerById(1L);

            // Assert
            assertThat(response).isNotNull();
            assertThat(response.getId()).isEqualTo(1L);
            assertThat(response.getEmail()).isEqualTo("alice@example.com");
        }

        @Test
        @DisplayName("should throw ResourceNotFoundException when customer does not exist")
        void shouldThrow_whenNotFound() {
            // Arrange
            when(customerRepository.findById(99L)).thenReturn(Optional.empty());

            // Act + Assert
            assertThatThrownBy(() -> customerService.getCustomerById(99L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("99");
        }
    }

    // Get all active customers

    @Nested
    @DisplayName("getAllActiveCustomers()")
    class GetAllActiveCustomers {

        @Test
        @DisplayName("should return only active customers")
        void shouldReturnActiveProducts() {
            // Arrange
            List<Customer> activeProducts = List.of(
                    buildCustomer(1L, "alice@example.com"),
                    buildCustomer(2L, "leo@example.com")
            );
            when(customerRepository.findByActiveTrue()).thenReturn(activeProducts);

            // Act
            List<CustomerResponse> responses = customerService.getAllActiveCustomers();

            // Assert
            assertThat(responses).hasSize(2);
            assertThat(responses)
                    .extracting(CustomerResponse::getEmail)
                    .containsExactly("alice@example.com", "leo@example.com");
        }

        @Test
        @DisplayName("should return empty list when no active customers exist")
        void shouldReturnEmptyList_whenNoneActive() {
            // Arrange
            when(customerRepository.findByActiveTrue()).thenReturn(List.of());

            // Act
            List<CustomerResponse> responses = customerService.getAllActiveCustomers();

            // Assert
            assertThat(responses).isEmpty();
        }
    }

    // Update customer

    @Nested
    @DisplayName("updateCustomer()")
    class UpdateCustomer {

        @Test
        @DisplayName("should update customer successfully when email is not taken")
        void shouldUpdateCustomer_whenEmailNotTaken() {
            // Arrange
            Customer existing = buildCustomer(1L, "alice@example.com");
            when(customerRepository.findById(1L)).thenReturn(Optional.of(existing));
            when(customerRepository.existsByEmail(anyString())).thenReturn(false);
//            when(customerRepository.existsByNationalId(anyString())).thenReturn(false);
//            when(customerRepository.existsByPhoneNumber(anyString())).thenReturn(false);
            when(customerRepository.save(any(Customer.class))).thenReturn(existing);

            // Act
            validRequest.setEmail("new@example.com");
            CustomerResponse response = customerService.updateCustomer(1L, validRequest);

            // Assert
            assertThat(response).isNotNull();

            // Verify
            verify(customerRepository).save(existing);
        }

        @Test
        @DisplayName("should throw BusinessException when new email belongs to another customer")
        void shouldThrowException_whenEmailConflict() {
            // Arrange
            Customer existing = buildCustomer(1L, "alice@example.com");
            when(customerRepository.findById(1L)).thenReturn(Optional.of(existing));
            when(customerRepository.existsByEmail("new@example.com")).thenReturn(true);

            validRequest.setEmail("new@example.com");

            // Act + Assert
            assertThatThrownBy(() -> customerService.updateCustomer(1L, validRequest))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("already in use");
        }
    }

    // Update loan limit

    @Nested
    @DisplayName("updateLoanLimit()")
    class UpdateLoanLimit {

        @Test
        @DisplayName("should update loan limit when new limit is above outstanding balance")
        void shouldUpdateLimit_whenValid() {
            // Arrange
            Customer customer = buildCustomer(1L, "alice@example.com");
            customer.setCurrentOutstandingBalance(new BigDecimal("10000"));
            customer.setLoanLimit(new BigDecimal("50000"));
            when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));
            when(customerRepository.save(any(Customer.class))).thenReturn(customer);

            UpdateLoanLimitRequest req = UpdateLoanLimitRequest.builder()
                    .loanLimit(new BigDecimal("100000"))
                    .build();

            // Act
            CustomerResponse response = customerService.updateLoanLimit(1L, req);

            // Assert
            assertThat(response).isNotNull();
            assertThat(customer.getLoanLimit()).isEqualByComparingTo("100000");

            // Verify
            verify(customerRepository).save(customer);
        }

        @Test
        @DisplayName("should throw BusinessException when new limit is below outstanding balance")
        void shouldThrow_whenNewLimitBelowOutstanding() {
            // Arrange
            Customer customer = buildCustomer(1L, "alice@example.com");
            customer.setCurrentOutstandingBalance(new BigDecimal("30000"));
            when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));

            UpdateLoanLimitRequest req = UpdateLoanLimitRequest.builder()
                    .loanLimit(new BigDecimal("20000"))    // less than outstanding 30000
                    .build();

            // Act + Assert
            assertThatThrownBy(() -> customerService.updateLoanLimit(1L, req))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("cannot be less than current outstanding");
        }
    }

    // Update outstanding balance

    @Nested
    @DisplayName("updateOutstandingBalance()")
    class UpdateOutstandingBalance {

        @Test
        @DisplayName("INCREASE - should add amount to outstanding balance")
        void shouldIncreaseBalance() {
            // Arrange
            Customer customer = buildCustomer(1L, "alice@example.com");
            customer.setLoanLimit(new BigDecimal("100000"));
            customer.setCurrentOutstandingBalance(new BigDecimal("10000"));
            when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));
            when(customerRepository.save(any(Customer.class))).thenReturn(customer);

            UpdateBalanceRequest req = UpdateBalanceRequest.builder()
                    .amount(new BigDecimal("20000"))
                    .operation(BalanceUpdateOperation.INCREASE)
                    .build();

            // Act
            customerService.updateOutstandingBalance(1L, req);

            // Assert
            assertThat(customer.getCurrentOutstandingBalance()).isEqualByComparingTo("30000");
        }

        @Test
        @DisplayName("INCREASE - should throw BusinessException when it would exceed loan limit")
        void shouldThrow_whenIncreaseBeyondLimit() {
            // Arrange
            Customer customer = buildCustomer(1L, "alice@example.com");
            customer.setLoanLimit(new BigDecimal("50000"));
            customer.setCurrentOutstandingBalance(new BigDecimal("40000"));
            when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));

            UpdateBalanceRequest req = UpdateBalanceRequest.builder()
                    .amount(new BigDecimal("20000"))   // 40k + 20k = 60k > limit 50k
                    .operation(BalanceUpdateOperation.INCREASE)
                    .build();

            // Act + Assert
            assertThatThrownBy(() -> customerService.updateOutstandingBalance(1L, req))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("exceed customer loan limit");
        }

        @Test
        @DisplayName("DECREASE - should subtract amount from outstanding balance")
        void shouldDecreaseBalance() {
            // Arrange
            Customer customer = buildCustomer(1L, "alice@example.com");
            customer.setCurrentOutstandingBalance(new BigDecimal("30000"));
            when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));
            when(customerRepository.save(any(Customer.class))).thenReturn(customer);

            UpdateBalanceRequest req = UpdateBalanceRequest.builder()
                    .amount(new BigDecimal("10000"))
                    .operation(BalanceUpdateOperation.DECREASE)
                    .build();

            // Act
            customerService.updateOutstandingBalance(1L, req);

            // Assert
            assertThat(customer.getCurrentOutstandingBalance()).isEqualByComparingTo("20000");
        }

        @Test
        @DisplayName("DECREASE - should not go below zero")
        void shouldNotGoBelowZero() {
            // Arrange
            Customer customer = buildCustomer(1L, "alice@example.com");
            customer.setCurrentOutstandingBalance(new BigDecimal("5000"));
            when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));
            when(customerRepository.save(any(Customer.class))).thenReturn(customer);

            UpdateBalanceRequest req = UpdateBalanceRequest.builder()
                    .amount(new BigDecimal("9000"))      // Repayment larger than outstanding
                    .operation(BalanceUpdateOperation.DECREASE)
                    .build();

            // Act
            customerService.updateOutstandingBalance(1L, req);

            // Assert
            assertThat(customer.getCurrentOutstandingBalance()).isEqualByComparingTo("0");
        }

        @Test
        @DisplayName("should throw exception for unknown operation")
        void shouldThrow_whenOperationIsInvalid() {
            // Arrange
            Customer customer = buildCustomer(1L, "alice@example.com");
            when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));

            UpdateBalanceRequest req = UpdateBalanceRequest.builder()
                    .amount(new BigDecimal("1000"))
                    .operation(null)
                    .build();

            // Act + Assert
            assertThatThrownBy(() -> customerService.updateOutstandingBalance(1L, req))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("Operation must be INCREASE or DECREASE");
        }
    }

    // Deactivate customer

    @Nested
    @DisplayName("deactivateCustomer()")
    class DeactivateCustomer {

        @Test
        @DisplayName("should set active=false and persist")
        void shouldDeactivate() {
            // Arrange
            Customer customer = buildCustomer(1L, "alice@example.com");
            customer.setActive(true);
            when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));
            when(customerRepository.save(any(Customer.class))).thenReturn(customer);

            // Act
            customerService.deactivateCustomer(1L);

            // Assert
            assertThat(customer.getActive()).isFalse();

            // Verify
            verify(customerRepository).save(customer);
        }
    }

    // Helper builder

    private Customer buildCustomer(Long id, String email) {
        return Customer.builder()
                .id(id)
                .firstName("Alice")
                .lastName("Mwangi")
                .email(email)
                .phoneNumber("+254700000001")
                .dateOfBirth(LocalDate.of(1990, 5, 15))
                .nationalId("KE-001-1990")
                .loanLimit(BigDecimal.ZERO)
                .currentOutstandingBalance(BigDecimal.ZERO)
                .creditScore(500)
                .preferredNotificationChannel(NotificationChannel.EMAIL)
                .active(true)
                .build();
    }
}
