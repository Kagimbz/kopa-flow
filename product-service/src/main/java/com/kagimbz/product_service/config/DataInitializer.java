package com.kagimbz.product_service.config;

import com.kagimbz.common_lib.enums.loan.LoanStructure;
import com.kagimbz.common_lib.enums.product.FeeCalculationType;
import com.kagimbz.common_lib.enums.product.FeeType;
import com.kagimbz.common_lib.enums.product.TenureType;
import com.kagimbz.product_service.model.LoanProduct;
import com.kagimbz.product_service.model.ProductFee;
import com.kagimbz.product_service.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/** Inserts seed data once on startup if the products table is empty. */

@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements ApplicationRunner {

    private final ProductRepository productRepository;

    @Override
    public void run(ApplicationArguments args) {
        if (productRepository.count() > 0) {
            log.info("Product seed data already present - skipping.");
            return;
        }

        // Product 1: 30-Day Payday Loan
        LoanProduct payday = LoanProduct.builder()
                .name("30-Day Payday Loan")
                .description("Short-term lump sum loan repaid in full after 30 days")
                .tenureValue(30)
                .tenureType(TenureType.DAYS)
                .minimumAmount(new BigDecimal("1000.00"))
                .maximumAmount(new BigDecimal("50000.00"))
                .interestRate(new BigDecimal("0.0500"))
                .loanStructure(LoanStructure.LUMP_SUM)
                .consolidatedBillingEnabled(false)
                .gracePeriodDays(3)
                .active(true)
                .build();

        payday.addFee(ProductFee.builder()
                .feeType(FeeType.SERVICE_FEE)
                .calculationType(FeeCalculationType.PERCENTAGE)
                .amount(new BigDecimal("0.0300"))
                .daysAfterDue(0)
                .description("Origination fee: 3% of principal")
                .build());
        payday.addFee(ProductFee.builder()
                .feeType(FeeType.LATE_FEE)
                .calculationType(FeeCalculationType.FIXED)
                .amount(new BigDecimal("500.00"))
                .daysAfterDue(1)
                .description("Late fee applied 1 day after due date")
                .build());
        payday.addFee(ProductFee.builder()
                .feeType(FeeType.DAILY_FEE)
                .calculationType(FeeCalculationType.PERCENTAGE)
                .amount(new BigDecimal("0.0010"))
                .daysAfterDue(0)
                .description("Daily fee: 0.1% of outstanding balance")
                .build());


        // Product 2: 12-Month Installment Loan
        LoanProduct installment = LoanProduct.builder()
                .name("12-Month Installment Loan")
                .description("Medium-term loan repaid in 12 equal monthly installments")
                .tenureValue(12)
                .tenureType(TenureType.MONTHS)
                .minimumAmount(new BigDecimal("5000.00"))
                .maximumAmount(new BigDecimal("200000.00"))
                .interestRate(new BigDecimal("0.1800"))
                .loanStructure(LoanStructure.INSTALLMENT)
                .consolidatedBillingEnabled(true)
                .gracePeriodDays(5)
                .active(true)
                .build();

        installment.addFee(ProductFee.builder()
                .feeType(FeeType.SERVICE_FEE)
                .calculationType(FeeCalculationType.FIXED)
                .amount(new BigDecimal("2000.00"))
                .daysAfterDue(0)
                .description("Fixed origination fee")
                .build());
        installment.addFee(ProductFee.builder()
                .feeType(FeeType.LATE_FEE)
                .calculationType(FeeCalculationType.PERCENTAGE)
                .amount(new BigDecimal("0.0500"))
                .daysAfterDue(3)
                .description("Late fee: 5% of installment, triggered 3 days overdue")
                .build());

        productRepository.saveAll(List.of(payday, installment));
        log.info("Seed data inserted: 2 loan products.");
    }
}
