package com.kagimbz.notification_service.service.channel;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * Sends notification emails via JavaMail.
 */
@Slf4j
@Service
public class EmailSender implements ChannelSender {
    private final JavaMailSender mailSender;

    @Value("${spring.mail.username:}")
    private String fromAddress;

    @Value("${kopa-flow.email.enabled:false}")
    private boolean emailEnabled;

    public EmailSender(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    /**
     * Sends a plain-text email.
     *
     * @param to      recipient email address
     * @param subject email subject line (resolved from template)
     * @param body    email body text (resolved from template)
     */
    public void send(String to, String subject, String body) {
        if (!emailEnabled) {
            // Simulated send - log to console
            log.info("===================================================");
            log.info("||   [EMAIL SIMULATION]");
            log.info("||   To      : {}", to);
            log.info("||   Subject : {}", subject);
            log.info("||   Body    :");
            log.info("||   {}", body);
            log.info("===================================================");
            return;
        }

        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromAddress);
            message.setTo(to);
            message.setSubject(subject != null ? subject : "(no subject)");
            message.setText(body);
            mailSender.send(message);
            log.info("Email sent successfully to {}", to);
        } catch (Exception e) {
            log.error("Failed to send email to {}: {}", to, e.getMessage());
            throw new RuntimeException("Email delivery failed: " + e.getMessage(), e);
        }
    }
}
