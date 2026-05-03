package com.kagimbz.loan_service.dto.response;

import com.kagimbz.common_lib.enums.notification.NotificationChannel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/** Lightweight response used by the customer-service client. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerSummary {
    private Long id;
    private String firstName;
    private String lastName;
    private String email;
    private String phoneNumber;
    private BigDecimal loanLimit;
    private BigDecimal currentOutstandingBalance;
    private BigDecimal availableLimit;
    private NotificationChannel preferredNotificationChannel;
}
