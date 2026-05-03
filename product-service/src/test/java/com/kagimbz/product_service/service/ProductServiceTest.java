package com.kagimbz.product_service.service;

import com.kagimbz.common_lib.enums.product.FeeCalculationType;
import com.kagimbz.common_lib.enums.product.FeeType;
import com.kagimbz.common_lib.enums.loan.LoanStructure;
import com.kagimbz.common_lib.enums.product.TenureType;
import com.kagimbz.common_lib.exception.BusinessException;
import com.kagimbz.common_lib.exception.ResourceNotFoundException;
import com.kagimbz.product_service.dto.request.CreateProductRequest;
import com.kagimbz.product_service.dto.request.FeeRequest;
import com.kagimbz.product_service.dto.response.ProductResponse;
import com.kagimbz.product_service.model.LoanProduct;
import com.kagimbz.product_service.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link ProductService} - no Spring context is loaded.
 * The repository is mocked with Mockito so tests run in milliseconds.
 *
 * Test structure uses JUnit 5 @Nested classes to group related scenarios.
 */
@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    // Test doubles

    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private ProductService productService;

    // Fixtures

    private CreateProductRequest validRequest;

    @BeforeEach
    void setUp() {
        validRequest = CreateProductRequest.builder()
                .name("Test Loan Product")
                .description("A test product")
                .tenureValue(30)
                .tenureType(TenureType.DAYS)
                .minimumAmount(new BigDecimal("1000"))
                .maximumAmount(new BigDecimal("50000"))
                .interestRate(new BigDecimal("0.05"))
                .loanStructure(LoanStructure.LUMP_SUM)
                .consolidatedBillingEnabled(false)
                .gracePeriodDays(3)
                .fees(List.of(
                        FeeRequest.builder()
                                .feeType(FeeType.SERVICE_FEE)
                                .calculationType(FeeCalculationType.PERCENTAGE)
                                .amount(new BigDecimal("0.03"))
                                .description("Origination fee")
                                .build()
                ))
                .build();
    }

    // Create product

    @Nested
    @DisplayName("createProduct()")
    class CreateProduct {

        @Test
        @DisplayName("should create product successfully when name is unique")
        void shouldCreateProduct_whenNameIsUnique() {
            // Arrange: name does not exist yet
            when(productRepository.findByName(anyString())).thenReturn(Optional.empty());

            // Build the entity the repo will return after save
            LoanProduct savedProduct = buildProductEntity(1L, "Test Loan Product");
            when(productRepository.save(any(LoanProduct.class))).thenReturn(savedProduct);

            // Act
            ProductResponse response = productService.createProduct(validRequest);

            // Assert
            assertThat(response).isNotNull();
            assertThat(response.getId()).isEqualTo(1L);
            assertThat(response.getName()).isEqualTo("Test Loan Product");
            assertThat(response.getActive()).isTrue();

            // Verify the repo was actually called once
            verify(productRepository).save(any(LoanProduct.class));
        }

        @Test
        @DisplayName("should throw BusinessException when product name already exists")
        void shouldThrowException_whenNameAlreadyExists() {
            // Arrange: name is already taken
            when(productRepository.findByName("Test Loan Product"))
                    .thenReturn(Optional.of(buildProductEntity(1L, "Test Loan Product")));

            // Act + Assert
            assertThatThrownBy(() -> productService.createProduct(validRequest))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("already exists");

            // Verify save was never called
            verify(productRepository, never()).save(any());
        }

        @Test
        @DisplayName("should throw BusinessException when minimumAmount exceeds maximumAmount")
        void shouldThrowException_whenMinExceedsMax() {
            // Arrange: invalid range (min > max)
            when(productRepository.findByName(anyString())).thenReturn(Optional.empty());
            validRequest.setMinimumAmount(new BigDecimal("60000"));
            validRequest.setMaximumAmount(new BigDecimal("50000"));

            // Act + Assert
            assertThatThrownBy(() -> productService.createProduct(validRequest))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("Minimum amount cannot exceed maximum amount");
        }

        @Test
        @DisplayName("should create product with no fees when fees list is null")
        void shouldCreateProduct_withNoFees() {
            // Arrange: name does not exist yet
            when(productRepository.findByName(anyString())).thenReturn(Optional.empty());
            validRequest.setFees(null);

            // Build the entity the repo will return after save
            LoanProduct savedProduct = buildProductEntity(1L, "Test Loan Product");
            when(productRepository.save(any())).thenReturn(savedProduct);

            // Act
            ProductResponse response = productService.createProduct(validRequest);

            // Assert
            assertThat(response).isNotNull();

            // Verify
            verify(productRepository).save(any(LoanProduct.class));
        }
    }

    // Get product

    @Nested
    @DisplayName("getProductById()")
    class GetProductById {

        @Test
        @DisplayName("should return product when it exists")
        void shouldReturnProduct_whenExists() {
            // Build the entity the repo will return
            LoanProduct product = buildProductEntity(1L, "Test Loan Product");
            when(productRepository.findById(1L)).thenReturn(Optional.of(product));

            // Act
            ProductResponse response = productService.getProductById(1L);

            // Assert
            assertThat(response).isNotNull();
            assertThat(response.getId()).isEqualTo(1L);
            assertThat(response.getName()).isEqualTo("Test Loan Product");
        }

        @Test
        @DisplayName("should throw ResourceNotFoundException when product does not exist")
        void shouldThrowException_whenNotFound() {
            // Arrange: non-existent product
            when(productRepository.findById(99L)).thenReturn(Optional.empty());

            // Act + Assert
            assertThatThrownBy(() -> productService.getProductById(99L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("99");
        }
    }

    // Get all active

    @Nested
    @DisplayName("getAllActiveProducts()")
    class GetAllActiveProducts {

        @Test
        @DisplayName("should return only active products")
        void shouldReturnActiveProducts() {
            // Arrange
            List<LoanProduct> activeProducts = List.of(
                    buildProductEntity(1L, "Product A"),
                    buildProductEntity(2L, "Product B")
            );
            when(productRepository.findByActiveTrue()).thenReturn(activeProducts);

            // Act
            List<ProductResponse> responses = productService.getAllActiveProducts();

            // Assert
            assertThat(responses).hasSize(2);
            assertThat(responses)
                    .extracting(ProductResponse::getName)
                    .containsExactly("Product A", "Product B");
        }

        @Test
        @DisplayName("should return empty list when no active products exist")
        void shouldReturnEmptyList_whenNoneActive() {
            // Arrange
            when(productRepository.findByActiveTrue()).thenReturn(List.of());

            // Act
            List<ProductResponse> responses = productService.getAllActiveProducts();

            // Assert
            assertThat(responses).isEmpty();
        }
    }

    // Deactivate

    @Nested
    @DisplayName("deactivateProduct()")
    class DeactivateProduct {

        @Test
        @DisplayName("should set active=false and save the product")
        void shouldDeactivateProduct() {
            // Arrange
            LoanProduct product = buildProductEntity(1L, "Test Loan Product");
            product.setActive(true);
            when(productRepository.findById(1L)).thenReturn(Optional.of(product));
            when(productRepository.save(any())).thenReturn(product);

            // Act
            productService.deactivateProduct(1L);

            // Assert
            assertThat(product.getActive()).isFalse();

            // Verify
            verify(productRepository).save(product);
        }

        @Test
        @DisplayName("should throw ResourceNotFoundException when deactivating non-existent product")
        void shouldThrowException_whenProductNotFound() {
            // Arrange
            when(productRepository.findById(999L)).thenReturn(Optional.empty());

            // Act + Assert
            assertThatThrownBy(() -> productService.deactivateProduct(999L))
                    .isInstanceOf(ResourceNotFoundException.class);
        }
    }

    // Update product

    @Nested
    @DisplayName("updateProduct()")
    class UpdateProduct {

        @Test
        @DisplayName("should update product successfully")
        void shouldUpdateProduct() {
            // Arrange
            LoanProduct existing = buildProductEntity(1L, "Old Name");
            when(productRepository.findById(1L)).thenReturn(Optional.of(existing));
            when(productRepository.existsByNameAndIdNot("New Name", 1L)).thenReturn(false);
            when(productRepository.save(any())).thenReturn(existing);

            // Act
            validRequest.setName("New Name");
            ProductResponse response = productService.updateProduct(1L, validRequest);

            // Assert
            assertThat(response).isNotNull();

            // Verify
            verify(productRepository).save(existing);
        }

        @Test
        @DisplayName("should throw BusinessException when new name belongs to another product")
        void shouldThrowException_whenNameConflict() {
            // Arrange
            LoanProduct existing = buildProductEntity(1L, "Old Name");
            when(productRepository.findById(1L)).thenReturn(Optional.of(existing));
            when(productRepository.existsByNameAndIdNot("Taken Name", 1L)).thenReturn(true);

            validRequest.setName("Taken Name");

            // Act + Assert
            assertThatThrownBy(() -> productService.updateProduct(1L, validRequest))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("already exists");
        }
    }

    // Helper builder

    private LoanProduct buildProductEntity(Long id, String name) {
        return LoanProduct.builder()
                .id(id)
                .name(name)
                .description("Description")
                .tenureValue(30)
                .tenureType(TenureType.DAYS)
                .minimumAmount(new BigDecimal("1000"))
                .maximumAmount(new BigDecimal("50000"))
                .interestRate(new BigDecimal("0.05"))
                .loanStructure(LoanStructure.LUMP_SUM)
                .consolidatedBillingEnabled(false)
                .gracePeriodDays(3)
                .active(true)
                .build();
    }
}