package com.kagimbz.notification_service.dto.response;

import com.kagimbz.common_lib.enums.notification.NotificationChannel;
import com.kagimbz.common_lib.enums.notification.NotificationEventType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Full template representation returned on GET / POST / PUT.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TemplateResponse {
    private Long id;
    private NotificationEventType eventType;
    private NotificationChannel channel;
    private String subject;
    private String body;
    private Boolean active;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
