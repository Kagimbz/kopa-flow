package com.kagimbz.notification_service.service;

import com.kagimbz.common_lib.enums.notification.NotificationChannel;
import com.kagimbz.common_lib.enums.notification.NotificationEventType;
import com.kagimbz.common_lib.enums.notification.NotificationLogStatus;
import com.kagimbz.common_lib.event.LoanNotificationEvent;
import com.kagimbz.notification_service.model.NotificationLog;
import com.kagimbz.notification_service.model.NotificationTemplate;
import com.kagimbz.notification_service.repository.NotificationLogRepository;
import com.kagimbz.notification_service.repository.NotificationTemplateRepository;
import com.kagimbz.notification_service.service.channel.EmailSender;
import com.kagimbz.notification_service.service.channel.SmsSender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link NotificationService}.
 *
 * Key scenarios:
 * - Successful dispatch to EMAIL and SMS channels
 * - Template variable {{placeholder}} resolution
 * - SKIPPED status when no template is found
 * - FAILED status when the sender throws
 * - Preferred channel routing
 */
@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationTemplateRepository templateRepository;
    @Mock
    private NotificationLogRepository logRepository;
    @Mock
    private EmailSender emailSender;
    @Mock
    private SmsSender smsSender;

    @InjectMocks
    private NotificationService notificationService;

    // Fixtures

    private LoanNotificationEvent event;

    @BeforeEach
    void setUp() {
        event = LoanNotificationEvent.builder()
                .loanId(42L)
                .customerId(1L)
                .customerEmail("alice@example.com")
                .customerPhone("+254700000001")
                .eventType(NotificationEventType.LOAN_DISBURSED)
                .amount(new BigDecimal("20000"))
                .dueDate(LocalDate.now().plusDays(30))
                .templateVariables(Map.of(
                        "customerName",       "Alice Mwangi",
                        "loanId",             "42",
                        "amount",             "20000",
                        "dueDate",            LocalDate.now().plusDays(30).toString(),
                        "outstandingBalance", "20000"
                ))
                .build();
    }

    // Email dispatch

    @Nested
    @DisplayName("processEvent() - EMAIL channel")
    class EmailDispatch {

        @Test
        @DisplayName("should resolve template variables and call emailSender.send()")
        void shouldSendEmail_whenTemplateExists() {
            // Arrange
            NotificationTemplate template = buildTemplate(
                    NotificationEventType.LOAN_DISBURSED,
                    NotificationChannel.EMAIL,
                    "Loan {{loanId}} Disbursed",
                    "Dear {{customerName}}, your loan of {{amount}} was disbursed. Due: {{dueDate}}."
            );
            when(templateRepository.findByEventTypeAndChannelAndActiveTrue(NotificationEventType.LOAN_DISBURSED, NotificationChannel.EMAIL))
                    .thenReturn(Optional.of(template));
            when(logRepository.save(any(NotificationLog.class))).thenReturn(new NotificationLog());
            doNothing().when(emailSender).send(anyString(), anyString(), anyString());

            // Act
            notificationService.processEvent(event);

            // Verify emailSender received the resolved subject and body
            ArgumentCaptor<String> toCaptor      = ArgumentCaptor.forClass(String.class);
            ArgumentCaptor<String> subjectCaptor = ArgumentCaptor.forClass(String.class);
            ArgumentCaptor<String> bodyCaptor    = ArgumentCaptor.forClass(String.class);

            verify(emailSender).send(toCaptor.capture(), subjectCaptor.capture(), bodyCaptor.capture());

            // Assert
            assertThat(toCaptor.getValue()).isEqualTo("alice@example.com");
            assertThat(subjectCaptor.getValue()).isEqualTo("Loan 42 Disbursed");
            assertThat(bodyCaptor.getValue())
                    .contains("Alice Mwangi")
                    .contains("20000")
                    .doesNotContain("{{");           // all placeholders must be resolved
        }

        @Test
        @DisplayName("should log SENT status after successful email delivery")
        void shouldLogSent_afterSuccessfulEmail() {
            // Arrange
            NotificationTemplate template = buildTemplate(
                    NotificationEventType.LOAN_DISBURSED,
                    NotificationChannel.EMAIL,
                    "Subject",
                    "Body {{customerName}}"
            );
            when(templateRepository.findByEventTypeAndChannelAndActiveTrue(NotificationEventType.LOAN_DISBURSED, NotificationChannel.EMAIL))
                    .thenReturn(Optional.of(template));
            when(logRepository.save(any(NotificationLog.class))).thenReturn(new NotificationLog());
            doNothing().when(emailSender).send(anyString(), anyString(), anyString());

            // Act
            notificationService.processEvent(event);

            // Verify save is called for EMAIL (SENT) and possibly SMS (SKIPPED)
            ArgumentCaptor<NotificationLog> logCaptor = ArgumentCaptor.forClass(NotificationLog.class);
            verify(logRepository, atLeastOnce()).save(logCaptor.capture());

            NotificationLog emailLog = logCaptor.getAllValues()
                    .stream()
                    .filter(l -> Objects.equals(l.getChannel(), NotificationChannel.EMAIL))
                    .findFirst()
                    .orElseThrow();

            // Assert
            assertThat(emailLog.getStatus()).isEqualTo(NotificationLogStatus.SENT);
            assertThat(emailLog.getLoanId()).isEqualTo(42L);
            assertThat(emailLog.getCustomerId()).isEqualTo(1L);
        }

        @Test
        @DisplayName("should log FAILED status when emailSender throws an exception")
        void shouldLogFailed_whenEmailSenderThrows() {
            // Arrange
            NotificationTemplate template = buildTemplate(
                    NotificationEventType.LOAN_DISBURSED,
                    NotificationChannel.EMAIL,
                    "Subject",
                    "Body"
            );
            when(templateRepository.findByEventTypeAndChannelAndActiveTrue(NotificationEventType.LOAN_DISBURSED, NotificationChannel.EMAIL))
                    .thenReturn(Optional.of(template));
            when(logRepository.save(any(NotificationLog.class))).thenReturn(new NotificationLog());
            doThrow(new RuntimeException("SMTP connection refused")).when(emailSender).send(anyString(), anyString(), anyString());

            // Act + Assert
            assertThatNoException().isThrownBy(() -> notificationService.processEvent(event));

            // Verify
            ArgumentCaptor<NotificationLog> logCaptor = ArgumentCaptor.forClass(NotificationLog.class);
            verify(logRepository, atLeastOnce()).save(logCaptor.capture());

            NotificationLog failedLog = logCaptor.getAllValues()
                    .stream()
                    .filter(l -> Objects.equals(l.getStatus(), NotificationLogStatus.FAILED))
                    .findFirst()
                    .orElseThrow();

            // Assert
            assertThat(failedLog.getErrorMessage()).contains("SMTP connection refused");
        }
    }

    // No template

    @Nested
    @DisplayName("processEvent() - no matching template")
    class NoTemplate {

        @Test
        @DisplayName("should log SKIPPED status when no active template exists for channel")
        void shouldLogSkipped_whenNoTemplate() {
            // Arrange
            when(templateRepository.findByEventTypeAndChannelAndActiveTrue(any(), any()))
                    .thenReturn(Optional.empty());
            when(logRepository.save(any(NotificationLog.class))).thenReturn(new NotificationLog());

            // Act
            notificationService.processEvent(event);

            // Verify
            verify(emailSender, never()).send(anyString(), anyString(), anyString());

            ArgumentCaptor<NotificationLog> logCaptor = ArgumentCaptor.forClass(NotificationLog.class);
            verify(logRepository, atLeastOnce()).save(logCaptor.capture());

            assertThat(logCaptor.getAllValues()).allSatisfy(l -> assertThat(l.getStatus()).isEqualTo(NotificationLogStatus.SKIPPED));
        }
    }

    // Template variable resolution

    @Nested
    @DisplayName("processEvent() - template variable resolution")
    class TemplateResolution {

        @Test
        @DisplayName("should replace all known placeholders and leave unknown ones unchanged")
        void shouldResolveKnownAndLeaveUnknown() {
            // Arrange
            NotificationTemplate template = buildTemplate(
                    NotificationEventType.LOAN_DISBURSED,
                    NotificationChannel.EMAIL,
                    "Your loan",
                    "Hi {{customerName}}, your loan {{loanId}} is {{unknownVar}}."
            );
            when(templateRepository.findByEventTypeAndChannelAndActiveTrue(NotificationEventType.LOAN_DISBURSED, NotificationChannel.EMAIL))
                    .thenReturn(Optional.of(template));
            when(logRepository.save(any(NotificationLog.class))).thenReturn(new NotificationLog());

            ArgumentCaptor<String> bodyCaptor = ArgumentCaptor.forClass(String.class);
            doNothing().when(emailSender).send(anyString(), anyString(), bodyCaptor.capture());

            // Act
            notificationService.processEvent(event);

            // Assert
            String resolvedBody = bodyCaptor.getValue();
            assertThat(resolvedBody)
                    .contains("Alice Mwangi")          // {{customerName}} resolved
                    .contains("42")                    // {{loanId}} resolved
                    .contains("{{unknownVar}}");       // unknown var left as-is
        }
    }

    // SMS preferred channel

    @Nested
    @DisplayName("processEvent() - SMS preferred channel")
    class SmsPreferredChannel {

        @Test
        @DisplayName("should dispatch to both EMAIL and SMS when customer prefers SMS")
        void shouldDispatchToBothChannels_whenSmsPref() {
            // Arrange
            event.setTemplateVariables(
                    Map.of(
                            "customerName", "Alice",
                            "loanId",       "42",
                            "preferredChannel", "SMS"   // customer prefers SMS
                    )
            );

            NotificationTemplate emailTpl = buildTemplate(
                    NotificationEventType.LOAN_DISBURSED,
                    NotificationChannel.EMAIL,
                    "Subject",
                    "Body {{customerName}}"
            );
            NotificationTemplate smsTpl = buildTemplate(
                    NotificationEventType.LOAN_DISBURSED,
                    NotificationChannel.SMS,
                    null,
                    "SMS: Hi {{customerName}}"
            );

            when(templateRepository.findByEventTypeAndChannelAndActiveTrue(NotificationEventType.LOAN_DISBURSED, NotificationChannel.EMAIL))
                    .thenReturn(Optional.of(emailTpl));
            when(templateRepository.findByEventTypeAndChannelAndActiveTrue(NotificationEventType.LOAN_DISBURSED, NotificationChannel.SMS))
                    .thenReturn(Optional.of(smsTpl));
            when(logRepository.save(any(NotificationLog.class))).thenReturn(new NotificationLog());
            doNothing().when(emailSender).send(anyString(), anyString(), anyString());
            doNothing().when(smsSender).send(anyString(), anyString());

            // Act
            notificationService.processEvent(event);

            // Verify
            verify(emailSender).send(anyString(), anyString(), anyString());
            verify(smsSender).send(anyString(), anyString());
        }
    }

    // Helper builder

    private NotificationTemplate buildTemplate(
            NotificationEventType eventType,
            NotificationChannel channel,
            String subject,
            String body
    ) {
        return NotificationTemplate.builder()
                .id(1L)
                .eventType(eventType)
                .channel(channel)
                .subject(subject)
                .body(body)
                .active(true)
                .build();
    }
}
