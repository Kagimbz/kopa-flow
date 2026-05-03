package com.kagimbz.notification_service.service;

import com.kagimbz.common_lib.enums.notification.NotificationChannel;
import com.kagimbz.common_lib.enums.notification.NotificationEventType;
import com.kagimbz.common_lib.enums.notification.NotificationLogStatus;
import com.kagimbz.common_lib.event.LoanNotificationEvent;
import com.kagimbz.notification_service.model.NotificationLog;
import com.kagimbz.notification_service.model.NotificationTemplate;
import com.kagimbz.notification_service.repository.NotificationLogRepository;
import com.kagimbz.notification_service.repository.NotificationTemplateRepository;
import com.kagimbz.notification_service.service.channel.ChannelSender;
import com.kagimbz.notification_service.service.channel.EmailSender;
import com.kagimbz.notification_service.service.channel.PushSender;
import com.kagimbz.notification_service.service.channel.SmsSender;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Core notification dispatch service.
 *
 * Responsibilities:
 * 1. Receive a {@link LoanNotificationEvent} from the loan-service.
 * 2. Determine which channels to notify (EMAIL, SMS, PUSH - based on customer preference).
 * 3. For each channel, find the matching active template.
 * 4. Resolve {{variable}} placeholders in the template.
 * 5. Delegate to the appropriate {@link ChannelSender} implementation.
 * 6. Write an audit record to {@link NotificationLog} regardless of outcome.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationTemplateRepository templateRepository;
    private final NotificationLogRepository logRepository;
    private final EmailSender emailSender;
    private final SmsSender smsSender;
    private final PushSender pushSender;

    // Regex pattern that matches {{variableName}} placeholders
    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\{\\{(\\w+)\\}\\}");

    // Main dispatch

    /**
     * Entry point called by the loan-service.
     */
    @Transactional
    public void processEvent(LoanNotificationEvent event) {
        log.info("Processing notification event: type={}, loanId={}, customerId={}",
                event.getEventType(), event.getLoanId(), event.getCustomerId()
        );

        NotificationChannel preferredChannel = resolvePreferredChannel(event);

        // Always send EMAIL if a template exists
        dispatchToChannel(event, NotificationChannel.EMAIL);

        // Additionally send to the preferred channel if it's not EMAIL
        if (!NotificationChannel.EMAIL.equals(preferredChannel)) {
            dispatchToChannel(event, preferredChannel);
        }
    }

    // Per-channel dispatch

    private void dispatchToChannel(LoanNotificationEvent event, NotificationChannel channel) {
        NotificationEventType eventType = event.getEventType();

        Optional<NotificationTemplate> templateOpt = templateRepository.findByEventTypeAndChannelAndActiveTrue(eventType, channel);

        if (templateOpt.isEmpty()) {
            log.warn("No active template for eventType={}, channel={} - skipping", eventType, channel);
            saveLog(event, channel, null, NotificationLogStatus.SKIPPED, "No active template found");
            return;
        }

        NotificationTemplate template = templateOpt.get();
        String resolvedBody = resolveTemplate(template.getBody(), event.getTemplateVariables());
        String resolvedSubject = template.getSubject() != null
                ? resolveTemplate(template.getSubject(), event.getTemplateVariables())
                : null;

        String recipient = NotificationChannel.EMAIL.equals(channel)
                ? event.getCustomerEmail()
                : event.getCustomerPhone();

        try {
            switch (channel) {
                case EMAIL -> emailSender.send(recipient, resolvedSubject, resolvedBody);
                case SMS   -> smsSender.send(recipient, resolvedBody);
                case PUSH  -> pushSender.send(String.valueOf(event.getCustomerId()), resolvedBody);
                default    -> log.warn("Unknown channel: {}", channel);
            }
            saveLog(event, channel, recipient, NotificationLogStatus.SENT, null);
            log.info("Notification SENT: eventType={}, channel={}, recipient={}",
                    eventType, channel, recipient
            );
        } catch (Exception e) {
            log.error("Notification FAILED: eventType={}, channel={}, error={}",
                    eventType, channel, e.getMessage()
            );
            saveLog(event, channel, recipient, NotificationLogStatus.FAILED, e.getMessage());
        }
    }

    // Template variable resolution

    /**
     * Replaces all {{key}} placeholders in the template string with values
     * from the variables map. Unknown variables are left as-is.
     *
     * Example:
     *   template  = "Dear {{customerName}}, your loan {{loanId}} is due on {{dueDate}}."
     *   variables = {customerName:"Alice", loanId:"42", dueDate:"2024-03-01"}
     *   result    = "Dear Alice, your loan 42 is due on 2024-03-01."
     */
    private String resolveTemplate(String template, Map<String, String> variables) {
        if (template == null || variables == null) return template;

        StringBuilder sb = new StringBuilder();
        Matcher matcher = PLACEHOLDER_PATTERN.matcher(template);
        while (matcher.find()) {
            String key = matcher.group(1);
            String value = variables.getOrDefault(key, "{{" + key + "}}");
            matcher.appendReplacement(sb, Matcher.quoteReplacement(value));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    // Helper methods

    private NotificationChannel resolvePreferredChannel(LoanNotificationEvent event) {
        // Get preferred channel from templateVariables if the loan-service included it. Fallback to EMAIL.
        if (event.getTemplateVariables() != null) {
            String pref = event.getTemplateVariables().get("preferredChannel");
            if (pref != null && !pref.isBlank()) return NotificationChannel.valueOf(pref);
        }
        return NotificationChannel.EMAIL;
    }

    private void saveLog(
            LoanNotificationEvent event,
            NotificationChannel channel,
            String recipient,
            NotificationLogStatus status,
            String errorMessage
    ) {
        NotificationLog log = NotificationLog.builder()
                .loanId(event.getLoanId())
                .customerId(event.getCustomerId())
                .eventType(event.getEventType())
                .channel(channel)
                .recipient(recipient)
                .status(status)
                .errorMessage(errorMessage)
                .build();
        logRepository.save(log);
    }
}
