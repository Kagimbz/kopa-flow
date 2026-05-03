package com.kagimbz.customer_service.dto.request;

import com.kagimbz.common_lib.enums.notification.NotificationChannel;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * Payload for creating or updating a customer record.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateCustomerRequest {

    @NotBlank
    private String firstName;

    @NotBlank
    private String lastName;

    @NotBlank
    @Email(message = "Must be a valid email address")
    private String email;

    @NotBlank
    @Pattern(regexp = "^\\+?[0-9]{10,12}$", message = "Phone number must be 10-12 digits, optionally prefixed with +")
    private String phoneNumber;

    @NotNull
    @Past(message = "Date of birth must be in the past")
    private LocalDate dateOfBirth;

    @NotBlank
    private String nationalId;

    // Address
    private String addressLine1;
    private String addressLine2;
    private String city;
    private String country;

    /**
     * Preferred notification channel: EMAIL / SMS / PUSH
     */
    @Builder.Default
    private NotificationChannel preferredNotificationChannel = NotificationChannel.EMAIL;
}
