package com.kagimbz.customer_service.repository;

import com.kagimbz.customer_service.model.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/** Spring Data JPA repository for Customer. */
@Repository
public interface CustomerRepository extends JpaRepository<Customer, Long> {

    /** Find customer by email. */
    Optional<Customer> findByEmail(String email);

    /** Find customer by national id. */
    Optional<Customer> findByNationalId(String nationalId);

    /** Find customer by phone number. */
    Optional<Customer> findByPhoneNumber(String phoneNumber);

    /** Find all currently active (non-archived) customers. */
    List<Customer> findByActiveTrue();

    /** Check if an email is already taken. */
    boolean existsByEmail(String email);

    /** Check if national id is already taken. */
    boolean existsByNationalId(String nationalId);

    /** Check if phone number is already taken. */
    boolean existsByPhoneNumber(String phoneNumber);
}
