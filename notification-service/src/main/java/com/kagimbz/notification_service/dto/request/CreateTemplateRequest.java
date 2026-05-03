package com.kagimbz.notification_service.dto.request;

import com.kagimbz.common_lib.enums.notification.NotificationChannel;
import com.kagimbz.common_lib.enums.notification.NotificationEventType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Payload for creating or updating a template.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateTemplateRequest {

    @NotNull
    private NotificationEventType eventType;

    @NotNull
    private NotificationChannel channel;

    /** Subject line - only relevant for EMAIL channel. */
    private String subject;

    @NotBlank(message = "Template body is required")
    private String body;
}
