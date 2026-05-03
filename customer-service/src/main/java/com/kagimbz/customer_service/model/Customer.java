package com.kagimbz.customer_service.model;

import com.kagimbz.common_lib.enums.notification.NotificationChannel;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Represents a customer with their personal details, contact info,
 * financial history and loan limit configuration.
 *
 * Design notes:
 * - {@code loanLimit} is the maximum total outstanding loan balance allowed.
 * - {@code creditScore} is an internal scoring field used to inform limit adjustments.
 * - {@code preferredNotificationChannel} drives which sender the notification-service uses.
 */
@Entity
@Table(
        name = "customers",
        indexes = {
                @Index(name = "idx_active", columnList = "active")
        }
)
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    // Personal details

    @Column(nullable = false)
    private String firstName;

    @Column(nullable = false)
    private String lastName;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false, unique = true)
    private String phoneNumber;

    @Column(nullable = false)
    private LocalDate dateOfBirth;

    @Column(nullable = false, unique = true)
    private String nationalId; // National ID / passport number


    // Address

    private String addressLine1;
    private String addressLine2;
    private String city;
    private String country;


    // Financial profile

    /**
     * Maximum cumulative outstanding loan balance for this customer.
     * Set by an underwriter or adjusted automatically by the risk engine.
     */
    @Column(nullable = false, precision = 15, scale = 2)
    @Builder.Default
    private BigDecimal loanLimit = BigDecimal.ZERO;

    /**
     * Current total outstanding principal across all active loans.
     * Updated by the loan-service on disbursement and repayment.
     */
    @Column(nullable = false, precision = 15, scale = 2)
    @Builder.Default
    private BigDecimal currentOutstandingBalance = BigDecimal.ZERO;

    /**
     * Internal credit score (0–1000). Higher is better.
     * Used for automated limit adjustments.
     */
    @Column(nullable = false)
    @Builder.Default
    private Integer creditScore = 500;


    // Notification preferences

    /** Preferred channel for notifications: EMAIL, SMS or PUSH. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private NotificationChannel preferredNotificationChannel = NotificationChannel.EMAIL;


    // Status

    @Column(nullable = false)
    @Builder.Default
    private Boolean active = true;


    // Auditing

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;


    // Helper method

    /** Returns the amount the customer can still borrow. */
    public BigDecimal getAvailableLimit() {
        return loanLimit.subtract(currentOutstandingBalance);
    }
}
