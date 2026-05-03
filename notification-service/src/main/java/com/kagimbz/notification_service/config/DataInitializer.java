package com.kagimbz.notification_service.config;

import com.kagimbz.common_lib.enums.notification.NotificationChannel;
import com.kagimbz.common_lib.enums.notification.NotificationEventType;
import com.kagimbz.notification_service.model.NotificationTemplate;
import com.kagimbz.notification_service.repository.NotificationTemplateRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Inserts seed notification templates once on startup if the
 * notification_templates table is empty.
 *
 * One template is created per (eventType, channel) pair.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements ApplicationRunner {

    private final NotificationTemplateRepository templateRepository;

    @Override
    public void run(ApplicationArguments args) {
        if (templateRepository.count() > 0) {
            log.info("Notification template seed data already present - skipping.");
            return;
        }

        List<NotificationTemplate> templates = List.of(

                // 1. LOAN_CREATED

                NotificationTemplate.builder()
                        .eventType(NotificationEventType.LOAN_CREATED)
                        .channel(NotificationChannel.EMAIL)
                        .subject("Your Loan Application - Ref #{{loanId}}")
                        .body("""
                    Dear {{customerName}},

                    Your loan application (Ref #{{loanId}}) for {{principalAmount}} \
                    has been received and is being processed.

                    Our team will disburse the funds shortly.

                    Thank you for choosing us.

                    KopaFlow Team""")
                        .active(true)
                        .build(),

                NotificationTemplate.builder()
                        .eventType(NotificationEventType.LOAN_CREATED)
                        .channel(NotificationChannel.SMS)
                        .subject(null)
                        .body("Hi {{customerName}}, your loan Ref#{{loanId}} for " +
                                "{{principalAmount}} is being processed. " +
                                "We will notify you once disbursed.")
                        .active(true)
                        .build(),

                // 2. LOAN_DISBURSED

                NotificationTemplate.builder()
                        .eventType(NotificationEventType.LOAN_DISBURSED)
                        .channel(NotificationChannel.EMAIL)
                        .subject("Loan Disbursed - Ref #{{loanId}}")
                        .body("""
                    Dear {{customerName}},

                    Great news! Your loan of {{principalAmount}} (Ref #{{loanId}}) \
                    has been disbursed to your account.

                    Repayment due date: {{dueDate}}
                    Outstanding balance: {{outstandingBalance}}

                    Please ensure timely repayment to avoid late fees.

                    KopaFlow Team""")
                        .active(true)
                        .build(),

                NotificationTemplate.builder()
                        .eventType(NotificationEventType.LOAN_DISBURSED)
                        .channel(NotificationChannel.SMS)
                        .subject(null)
                        .body("LOAN DISBURSED: {{principalAmount}} credited (Ref#{{loanId}}). " +
                                "Due: {{dueDate}}. Balance: {{outstandingBalance}}.")
                        .active(true)
                        .build(),

                // 3. LOAN_REPAYMENT

                NotificationTemplate.builder()
                        .eventType(NotificationEventType.LOAN_REPAYMENT)
                        .channel(NotificationChannel.EMAIL)
                        .subject("Repayment Received - Loan #{{loanId}}")
                        .body("""
                    Dear {{customerName}},

                    We have received your repayment of {{amount}} \
                    for loan Ref #{{loanId}}.

                    Remaining balance: {{outstandingBalance}}

                    Thank you!

                    KopaFlow Team""")
                        .active(true)
                        .build(),

                NotificationTemplate.builder()
                        .eventType(NotificationEventType.LOAN_REPAYMENT)
                        .channel(NotificationChannel.SMS)
                        .subject(null)
                        .body("Payment of {{amount}} received for loan #{{loanId}}. " +
                                "Remaining balance: {{outstandingBalance}}. Thank you!")
                        .active(true)
                        .build(),

                // 4. LOAN_OVERDUE

                NotificationTemplate.builder()
                        .eventType(NotificationEventType.LOAN_OVERDUE)
                        .channel(NotificationChannel.EMAIL)
                        .subject("URGENT: Overdue Loan - Ref #{{loanId}}")
                        .body("""
                    Dear {{customerName}},

                    Your installment for loan Ref #{{loanId}} is now OVERDUE.

                    Outstanding balance: {{outstandingBalance}}

                    Please make a payment immediately to avoid additional \
                    late fees and impact on your credit score.

                    If you have already made a payment, please disregard this notice.

                    KopaFlow Team""")
                        .active(true)
                        .build(),

                NotificationTemplate.builder()
                        .eventType(NotificationEventType.LOAN_OVERDUE)
                        .channel(NotificationChannel.SMS)
                        .subject(null)
                        .body("OVERDUE ALERT: Loan #{{loanId}} installment is past due. " +
                                "Balance: {{outstandingBalance}}. " +
                                "Please pay immediately to avoid late fees.")
                        .active(true)
                        .build(),

                // 5. LOAN_CLOSED

                NotificationTemplate.builder()
                        .eventType(NotificationEventType.LOAN_CLOSED)
                        .channel(NotificationChannel.EMAIL)
                        .subject("Loan Fully Repaid - Ref #{{loanId}}")
                        .body("""
                    Dear {{customerName}},

                    Congratulations! Your loan Ref #{{loanId}} has been \
                    fully repaid and is now closed.

                    Thank you for your excellent repayment record.

                    You are eligible to apply for a new loan at any time.

                    KopaFlow Team""")
                        .active(true)
                        .build(),

                NotificationTemplate.builder()
                        .eventType(NotificationEventType.LOAN_CLOSED)
                        .channel(NotificationChannel.SMS)
                        .subject(null)
                        .body("Congratulations {{customerName}}! " +
                                "Loan #{{loanId}} is fully paid and closed. Thank you!")
                        .active(true)
                        .build(),

                // 6. DUE_DATE_REMINDER

                NotificationTemplate.builder()
                        .eventType(NotificationEventType.DUE_DATE_REMINDER)
                        .channel(NotificationChannel.EMAIL)
                        .subject("Payment Reminder - Loan #{{loanId}} installment due {{dueDate}}")
                        .body("""
                    Dear {{customerName}},

                    This is a friendly reminder that your loan installment towards \
                    {{outstandingBalance}} is due on {{dueDate}}.

                    Please ensure your account has sufficient funds.

                    KopaFlow Team""")
                        .active(true)
                        .build(),

                NotificationTemplate.builder()
                        .eventType(NotificationEventType.DUE_DATE_REMINDER)
                        .channel(NotificationChannel.SMS)
                        .subject(null)
                        .body("REMINDER: Loan #{{loanId}} installment towards {{outstandingBalance}} " +
                                "due on {{dueDate}}. Please pay on time.")
                        .active(true)
                        .build(),

                // 7. LATE_FEE_APPLIED

                NotificationTemplate.builder()
                        .eventType(NotificationEventType.LATE_FEE_APPLIED)
                        .channel(NotificationChannel.EMAIL)
                        .subject("Late Fee Applied - Loan #{{loanId}}")
                        .body("""
                    Dear {{customerName}},

                    A late fee of {{amount}} has been applied to your loan \
                    Ref #{{loanId}} due to overdue repayment.

                    Current outstanding balance: {{outstandingBalance}}

                    To stop further fees, please make a payment immediately.

                    KopaFlow Team""")
                        .active(true)
                        .build(),

                NotificationTemplate.builder()
                        .eventType(NotificationEventType.LATE_FEE_APPLIED)
                        .channel(NotificationChannel.SMS)
                        .subject(null)
                        .body("Late fee of {{amount}} charged on loan #{{loanId}}. " +
                                "Outstanding: {{outstandingBalance}}. Pay now to stop further fees.")
                        .active(true)
                        .build(),

                // 8. LOAN_WRITTEN_OFF

                NotificationTemplate.builder()
                        .eventType(NotificationEventType.LOAN_WRITTEN_OFF)
                        .channel(NotificationChannel.EMAIL)
                        .subject("Important Notice - Loan #{{loanId}} Written Off")
                        .body("""
                    Dear {{customerName}},

                    We regret to inform you that your loan Ref #{{loanId}} \
                    has been written off due to non-payment.

                    This will affect your credit score. \
                    Please contact us to discuss repayment options.

                    KopaFlow Team""")
                        .active(true)
                        .build(),

                NotificationTemplate.builder()
                        .eventType(NotificationEventType.LOAN_WRITTEN_OFF)
                        .channel(NotificationChannel.SMS)
                        .subject(null)
                        .body("NOTICE: Loan #{{loanId}} has been written off due to non-payment. " +
                                "Contact us to discuss your options.")
                        .active(true)
                        .build()
        );

        templateRepository.saveAll(templates);
        log.info("Seed data inserted: {} notification templates.", templates.size());
    }
}
