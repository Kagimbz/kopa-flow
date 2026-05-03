package com.kagimbz.notification_service.model;

import com.kagimbz.common_lib.enums.notification.NotificationChannel;
import com.kagimbz.common_lib.enums.notification.NotificationEventType;
import com.kagimbz.notification_service.service.NotificationService;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * A reusable notification template for a specific event type and channel.
 *
 * Template variables use {{variableName}} syntax.
 * Example subject: "Your loan {{loanId}} is due on {{dueDate}}"
 * Example body:    "Dear {{customerName}}, your repayment of {{amount}} is due on {{dueDate}}."
 *
 * The {@link NotificationService} resolves variables using the
 * {@code templateVariables} map from the incoming event.
 *
 * Uniqueness constraint: one template per (eventType, channel, active) combination.
 */
@Entity
@Table(
        name = "notification_templates",
        uniqueConstraints = @UniqueConstraint(columnNames = {"event_type", "channel", "active"}),
        indexes = {
                @Index(name = "idx_template_event", columnList = "event_type"),
                @Index(name = "idx_template_active", columnList = "active")
        }
)
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Matches a value from {@link NotificationEventType}. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NotificationEventType eventType;

    /** Matches a value from {@link NotificationChannel}. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NotificationChannel channel;

    /** Email subject line (relevant only for EMAIL channel). */
    @Column
    private String subject;

    /**
     * Message body with {{variable}} placeholders.
     */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String body;

    @Column(nullable = false)
    @Builder.Default
    private Boolean active = true;

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;
}
