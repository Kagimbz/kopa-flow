package com.kagimbz.product_service.controller;

import com.kagimbz.common_lib.dto.ApiResponse;
import com.kagimbz.product_service.dto.request.CreateProductRequest;
import com.kagimbz.product_service.dto.response.ProductResponse;
import com.kagimbz.product_service.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for the Product Module.
 * Base path: /api/v1/products
 */
@RestController
@RequestMapping("/api/v1/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    /**
     * POST /api/v1/products
     * Create a new loan product.
     *
     * @param request validated product configuration
     * @return 201 Created with the persisted product
     */
    @PostMapping
    public ResponseEntity<ApiResponse<ProductResponse>> createProduct(@Valid @RequestBody CreateProductRequest request) {
        ProductResponse created = productService.createProduct(request);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success("Product created successfully", created));
    }

    /**
     * GET /api/v1/products
     * List all active products (the public catalogue).
     */
    @GetMapping
    public ResponseEntity<ApiResponse<List<ProductResponse>>> getAllActiveProducts() {
        return ResponseEntity.ok(
                ApiResponse.success("Active products retrieved", productService.getAllActiveProducts())
        );
    }

    /**
     * GET /api/v1/products/all
     * List all products including inactive ones (admin view).
     */
    @GetMapping("/all")
    public ResponseEntity<ApiResponse<List<ProductResponse>>> getAllProducts() {
        return ResponseEntity.ok(
                ApiResponse.success("All products retrieved", productService.getAllProducts())
        );
    }

    /**
     * GET /api/v1/products/{id}
     * Retrieve a single product by its id.
     */
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ProductResponse>> getProductById(@PathVariable Long id) {
        return ResponseEntity.ok(
                ApiResponse.success("Product retrieved", productService.getProductById(id))
        );
    }

    /**
     * PUT /api/v1/products/{id}
     * Full replacement update of a product and its fees.
     */
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<ProductResponse>> updateProduct(
            @PathVariable Long id,
            @Valid @RequestBody CreateProductRequest request
    ) {
        ProductResponse updated = productService.updateProduct(id, request);
        return ResponseEntity.ok(ApiResponse.success("Product updated successfully", updated));
    }

    /**
     * DELETE /api/v1/products/{id}
     * Soft-delete: marks the product inactive.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deactivateProduct(@PathVariable Long id) {
        productService.deactivateProduct(id);
        return ResponseEntity.ok(ApiResponse.success("Product deactivated successfully"));
    }
}
