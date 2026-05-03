package com.kagimbz.notification_service.controller;

import com.kagimbz.common_lib.dto.ApiResponse;
import com.kagimbz.common_lib.event.LoanNotificationEvent;
import com.kagimbz.notification_service.dto.response.NotificationLogResponse;
import com.kagimbz.notification_service.model.NotificationLog;
import com.kagimbz.notification_service.repository.NotificationLogRepository;
import com.kagimbz.notification_service.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

/**
 * REST controller for the Notification Service.
 * Base path: /api/v1/notifications
 */
@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;
    private final NotificationLogRepository logRepository;

    /**
     * POST /api/v1/notifications/send
     * Notification dispatch (for testing) - triggers delivery for a loan event.
     */
    @PostMapping("/send")
    public ResponseEntity<ApiResponse<Void>> sendNotification(@RequestBody LoanNotificationEvent event) {
        notificationService.processEvent(event);
        return ResponseEntity.ok(ApiResponse.success("Notification sent"));
    }

    /**
     * GET /api/v1/notifications/logs/loan/{loanId}
     * Returns the full notification history for a specific loan.
     */
    @GetMapping("/logs/loan/{loanId}")
    public ResponseEntity<ApiResponse<List<NotificationLogResponse>>> getLogsByLoan(@PathVariable Long loanId) {
        List<NotificationLogResponse> logs = logRepository
                .findByLoanIdOrderBySentAtDesc(loanId)
                .stream()
                .map(this::mapLog)
                .collect(Collectors.toList());
        return ResponseEntity.ok(ApiResponse.success("Notification logs retrieved", logs));
    }

    /**
     * GET /api/v1/notifications/logs/customer/{customerId}
     * Returns all notifications sent to a customer across all their loans.
     */
    @GetMapping("/logs/customer/{customerId}")
    public ResponseEntity<ApiResponse<List<NotificationLogResponse>>> getLogsByCustomer(@PathVariable Long customerId) {
        List<NotificationLogResponse> logs = logRepository
                .findByCustomerIdOrderBySentAtDesc(customerId)
                .stream()
                .map(this::mapLog)
                .collect(Collectors.toList());
        return ResponseEntity.ok(ApiResponse.success("Customer notification logs retrieved", logs));
    }

    private NotificationLogResponse mapLog(NotificationLog log) {
        return NotificationLogResponse.builder()
                .id(log.getId())
                .loanId(log.getLoanId())
                .customerId(log.getCustomerId())
                .eventType(log.getEventType())
                .channel(log.getChannel())
                .recipient(log.getRecipient())
                .status(log.getStatus())
                .errorMessage(log.getErrorMessage())
                .sentAt(log.getSentAt())
                .build();
    }
}
