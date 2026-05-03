package com.kagimbz.product_service.service;

import com.kagimbz.common_lib.exception.BusinessException;
import com.kagimbz.common_lib.exception.ResourceNotFoundException;
import com.kagimbz.product_service.dto.request.CreateProductRequest;
import com.kagimbz.product_service.dto.request.FeeRequest;
import com.kagimbz.product_service.dto.response.FeeResponse;
import com.kagimbz.product_service.dto.response.ProductResponse;
import com.kagimbz.product_service.model.LoanProduct;
import com.kagimbz.product_service.model.ProductFee;
import com.kagimbz.product_service.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Business logic for loan product management.
 *
 * Responsibilities:
 *  1. Enforce constraints (unique names, valid amount ranges).
 *  2. Map between DTOs and JPA entities.
 *  3. Delegate persistence to the repository.
 *
 * All state-changing methods are @Transactional.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;

    // Create

    /**
     * Creates a new loan product.
     * Validates that the name is unique and min ≤ max before persisting.
     */
    @Transactional
    public ProductResponse createProduct(CreateProductRequest request) {
        // Check name uniqueness
        if (productRepository.findByName(request.getName()).isPresent()) {
            throw new BusinessException("A product with name '" + request.getName() + "' already exists");
        }

        // Check min amount ≤ max amount
        if (request.getMinimumAmount().compareTo(request.getMaximumAmount()) > 0) {
            throw new BusinessException("Minimum amount cannot exceed maximum amount");
        }

        // Map request to entity
        LoanProduct product = LoanProduct.builder()
                .name(request.getName())
                .description(request.getDescription())
                .tenureValue(request.getTenureValue())
                .tenureType(request.getTenureType())
                .minimumAmount(request.getMinimumAmount())
                .maximumAmount(request.getMaximumAmount())
                .interestRate(request.getInterestRate())
                .loanStructure(request.getLoanStructure())
                .consolidatedBillingEnabled(request.getConsolidatedBillingEnabled())
                .gracePeriodDays(request.getGracePeriodDays())
                .active(true)
                .build();

        // Attach fees
        if (request.getFees() != null) {
            request.getFees().forEach(feeReq -> product.addFee(mapFeeRequestToEntity(feeReq)));
        }

        LoanProduct saved = productRepository.save(product);
        log.info("Created loan product id={}, name={}", saved.getId(), saved.getName());
        return mapToResponse(saved);
    }

    // Read

    @Transactional(readOnly = true)
    public List<ProductResponse> getAllActiveProducts() {
        return productRepository.findByActiveTrue()
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> getAllProducts() {
        return productRepository.findAll()
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public ProductResponse getProductById(Long id) {
        return mapToResponse(findProductOrThrow(id));
    }

    // Update

    /** Full replacement update */
    @Transactional
    public ProductResponse updateProduct(Long id, CreateProductRequest request) {
        LoanProduct product = findProductOrThrow(id);

        // Check name uniqueness, excluding the product being updated
        if (productRepository.existsByNameAndIdNot(request.getName(), id)) {
            throw new BusinessException("A product with name '" + request.getName() + "' already exists");
        }

        // Check min amount ≤ max amount
        if (request.getMinimumAmount().compareTo(request.getMaximumAmount()) > 0) {
            throw new BusinessException("Minimum amount cannot exceed maximum amount");
        }

        // Update
        product.setName(request.getName());
        product.setDescription(request.getDescription());
        product.setTenureValue(request.getTenureValue());
        product.setTenureType(request.getTenureType());
        product.setMinimumAmount(request.getMinimumAmount());
        product.setMaximumAmount(request.getMaximumAmount());
        product.setInterestRate(request.getInterestRate());
        product.setLoanStructure(request.getLoanStructure());
        product.setConsolidatedBillingEnabled(request.getConsolidatedBillingEnabled());
        product.setGracePeriodDays(request.getGracePeriodDays());

        // Replace fees
        product.getFees().clear();
        if (request.getFees() != null) {
            request.getFees().forEach(feeReq -> product.addFee(mapFeeRequestToEntity(feeReq)));
        }

        log.info("Updated loan product id={}", id);
        return mapToResponse(productRepository.save(product));
    }

    // Deactivate

    /** Soft-delete. */
    @Transactional
    public void deactivateProduct(Long id) {
        LoanProduct product = findProductOrThrow(id);
        product.setActive(false);
        productRepository.save(product);
        log.info("Deactivated product id={}", id);
    }


    // Internal helper methods

    private LoanProduct findProductOrThrow(Long id) {
        return productRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("LoanProduct", id));
    }

    /** Maps a FeeRequest DTO to the ProductFee entity. */
    private ProductFee mapFeeRequestToEntity(FeeRequest req) {
        return ProductFee.builder()
                .feeType(req.getFeeType())
                .calculationType(req.getCalculationType())
                .amount(req.getAmount())
                .daysAfterDue(req.getDaysAfterDue())
                .description(req.getDescription())
                .build();
    }

    /** Converts a LoanProduct entity + its fees to a response DTO. */
    public ProductResponse mapToResponse(LoanProduct product) {
        List<FeeResponse> feeResponses = product.getFees().stream()
                .map(fee -> FeeResponse.builder()
                        .id(fee.getId())
                        .feeType(fee.getFeeType())
                        .calculationType(fee.getCalculationType())
                        .amount(fee.getAmount())
                        .daysAfterDue(fee.getDaysAfterDue())
                        .description(fee.getDescription())
                        .build())
                .collect(Collectors.toList());

        return ProductResponse.builder()
                .id(product.getId())
                .name(product.getName())
                .description(product.getDescription())
                .tenureValue(product.getTenureValue())
                .tenureType(product.getTenureType())
                .minimumAmount(product.getMinimumAmount())
                .maximumAmount(product.getMaximumAmount())
                .interestRate(product.getInterestRate())
                .loanStructure(product.getLoanStructure())
                .consolidatedBillingEnabled(product.getConsolidatedBillingEnabled())
                .gracePeriodDays(product.getGracePeriodDays())
                .active(product.getActive())
                .fees(feeResponses)
                .createdAt(product.getCreatedAt())
                .updatedAt(product.getUpdatedAt())
                .build();
    }
}
