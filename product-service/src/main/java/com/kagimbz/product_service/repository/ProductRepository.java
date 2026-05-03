package com.kagimbz.product_service.repository;

import com.kagimbz.product_service.model.LoanProduct;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/** Spring Data JPA repository for LoanProduct. */
@Repository
public interface ProductRepository extends JpaRepository<LoanProduct, Long> {

    /** Find all currently active (non-archived) products. */
    List<LoanProduct> findByActiveTrue();

    /** Check name uniqueness before creating a product. */
    Optional<LoanProduct> findByName(String name);

    /** Check if a product name is already taken (excluding the current record). */
    boolean existsByNameAndIdNot(String name, Long id);
}
