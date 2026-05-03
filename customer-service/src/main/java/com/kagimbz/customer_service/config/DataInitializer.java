package com.kagimbz.customer_service.config;

import com.kagimbz.customer_service.model.Customer;
import com.kagimbz.customer_service.repository.CustomerRepository;
import com.kagimbz.common_lib.enums.notification.NotificationChannel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Inserts seed data once on startup if the customers table is empty. */

@Component
@Slf4j
@RequiredArgsConstructor
public class DataInitializer implements ApplicationRunner {

    private final CustomerRepository customerRepository;

    @Override
    public void run(ApplicationArguments args) {
        if (customerRepository.count() > 0) {
            log.info("Customer seed data already present - skipping.");
            return;
        }

        // Customer 1: Leonard Omusula
        Customer leonard = Customer.builder()
                .firstName("Leonard")
                .lastName("Omusula")
                .email("leonard.omusula@example.com")
                .phoneNumber("+254700000001")
                .dateOfBirth(LocalDate.of(1990, 5, 15))
                .nationalId("KE-001-1990")
                .addressLine1("123 Westlands Rd")
                .addressLine2(null)
                .city("Nairobi")
                .country("Kenya")
                .loanLimit(new BigDecimal("100000.00"))
                .currentOutstandingBalance(BigDecimal.ZERO)
                .creditScore(720)
                .preferredNotificationChannel(NotificationChannel.EMAIL)
                .active(true)
                .build();

        // Customer 2: Bob Otieno
        Customer bob = Customer.builder()
                .firstName("Bob")
                .lastName("Otieno")
                .email("bob.otieno@example.com")
                .phoneNumber("+254700000002")
                .dateOfBirth(LocalDate.of(1985, 11, 20))
                .nationalId("KE-002-1985")
                .addressLine1("456 Mombasa Rd")
                .addressLine2(null)
                .city("Nairobi")
                .country("Kenya")
                .loanLimit(new BigDecimal("50000.00"))
                .currentOutstandingBalance(BigDecimal.ZERO)
                .creditScore(650)
                .preferredNotificationChannel(NotificationChannel.SMS)
                .active(true)
                .build();

        // Customer 3: Carol Njeri
        Customer carol = Customer.builder()
                .firstName("Carol")
                .lastName("Njeri")
                .email("carol.njeri@example.com")
                .phoneNumber("+254700000003")
                .dateOfBirth(LocalDate.of(1995, 2, 28))
                .nationalId("KE-003-1995")
                .addressLine1("789 Ngong Rd")
                .addressLine2(null)
                .city("Nairobi")
                .country("Kenya")
                .loanLimit(new BigDecimal("200000.00"))
                .currentOutstandingBalance(BigDecimal.ZERO)
                .creditScore(800)
                .preferredNotificationChannel(NotificationChannel.EMAIL)
                .active(true)
                .build();

        customerRepository.saveAll(List.of(leonard, bob, carol));
        log.info("Seed data inserted: 3 customers.");
    }
}
