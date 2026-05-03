package com.kagimbz.notification_service.event;

import com.kagimbz.common_lib.event.LoanNotificationEvent;
import com.kagimbz.notification_service.service.NotificationService;
import com.kagimbz.notification_service.config.KafkaConsumerConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

/**
 * Kafka consumer that receives loan lifecycle events published by the loan-service
 * and delegates processing to NotificationService.
 *
 * {@code @KafkaListener} binds the method to the "loan-events" topic using the
 * consumer group configured in {@link KafkaConsumerConfig}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LoanEventConsumer {

    private final NotificationService notificationService;

    /**
     * Kafka listener for loan lifecycle events published by the loan-service.
     */
    @KafkaListener(
            topics = "${kopa-flow.kafka.topic:loan-events}",
            groupId = "${kopa-flow.kafka.consumer-group:notification-service-group}",
            containerFactory = "kafkaListenerContainerFactory"
    ) public void handleLoanEvent(
            @Payload LoanNotificationEvent event,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String topic,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET) long offset
    ) {

        log.info("Received loan event from Kafka: topic={}, partition={}, offset={}, eventType={}, loanId={}",
                topic, partition, offset, event.getEventType(), event.getLoanId()
        );

        notificationService.processEvent(event);
    }

   /**
    * Kafka listener for messages that could not be processed successfully and were
    * routed to the Dead Letter Topic (DLT).
    */
    @KafkaListener(topics = "${kopa-flow.kafka.dlt.topic:loan-events.DLT}")
    public void handleDeadLetter(LoanNotificationEvent event) {
        log.error("Moved to DLT: {}", event);
    }
}
