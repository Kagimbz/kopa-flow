package com.kagimbz.customer_service.dto.response;

import com.kagimbz.common_lib.enums.notification.NotificationChannel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Full customer representation returned on GET / POST / PUT.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerResponse {
    private Long id;
    private String firstName;
    private String lastName;
    private String email;
    private String phoneNumber;
    private LocalDate dateOfBirth;
    private String nationalId;
    private String addressLine1;
    private String addressLine2;
    private String city;
    private String country;
    private BigDecimal loanLimit;
    private BigDecimal currentOutstandingBalance;
    private BigDecimal availableLimit;
    private Integer creditScore;
    private NotificationChannel preferredNotificationChannel;
    private Boolean active;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
