package com.kagimbz.notification_service.dto.response;

import com.kagimbz.common_lib.enums.notification.NotificationChannel;
import com.kagimbz.common_lib.enums.notification.NotificationEventType;
import com.kagimbz.common_lib.enums.notification.NotificationLogStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationLogResponse {
    private Long id;
    private Long loanId;
    private Long customerId;
    private NotificationEventType eventType;
    private NotificationChannel channel;
    private String recipient;
    private String messageBody;
    private NotificationLogStatus status;
    private String errorMessage;
    private LocalDateTime sentAt;
}
