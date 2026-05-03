package com.kagimbz.notification_service.config;

import com.kagimbz.common_lib.event.LoanNotificationEvent;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.*;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.ErrorHandlingDeserializer;
import org.springframework.kafka.support.serializer.JacksonJsonDeserializer;
import org.springframework.kafka.support.serializer.JacksonJsonSerializer;
import org.springframework.util.backoff.FixedBackOff;

import java.util.HashMap;
import java.util.Map;

/**
 * Configures the Kafka consumer that listens on the "loan-events" topic.
 *
 * ErrorHandlingDeserializer wraps JsonDeserializer so that a single
 * malformed message does not crash the consumer thread - it is logged
 * and skipped instead.
 */
@Configuration
public class KafkaConsumerConfig {

    @Value("${spring.kafka.bootstrap-servers:localhost:9092}")
    private String bootstrapServers;

    @Value("${kopa-flow.kafka.consumer-group:notification-service-group}")
    private String consumerGroup;

    @Bean
    public ConsumerFactory<String, LoanNotificationEvent> consumerFactory() {
        Map<String, Object> config = new HashMap<>();

        // Kafka broker address
        config.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);

        // Consumer group id
        config.put(ConsumerConfig.GROUP_ID_CONFIG, consumerGroup);

        // Start from the earliest unread offset if no committed offset exists
        config.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");

        // Wrap key deserializer with error handler
        config.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, ErrorHandlingDeserializer.class);
        config.put(ErrorHandlingDeserializer.KEY_DESERIALIZER_CLASS, StringDeserializer.class);

        // Wrap value deserializer with error handler
        config.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, ErrorHandlingDeserializer.class);
        config.put(ErrorHandlingDeserializer.VALUE_DESERIALIZER_CLASS, JacksonJsonDeserializer.class);

        // Tell JacksonJsonDeserializer which package to trust for deserialization
        config.put(JacksonJsonDeserializer.TRUSTED_PACKAGES, "com.kagimbz.common_lib.*");

        /*
        Use the full class name embedded in the Kafka message header
        by the producer to deserialize back to the correct type
        */
        config.put(JacksonJsonDeserializer.USE_TYPE_INFO_HEADERS, true);

        return new DefaultKafkaConsumerFactory<>(config);
    }

    /**
     * The listener container factory wires the consumer factory to
     * all @KafkaListener methods in this service.
     * setConcurrency(3) means 3 threads - one per topic partition.
     */
    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, LoanNotificationEvent> kafkaListenerContainerFactory(
            ConsumerFactory<String, LoanNotificationEvent> consumerFactory,
            DefaultErrorHandler errorHandler
    ) {
        ConcurrentKafkaListenerContainerFactory<String, LoanNotificationEvent> factory =
                new ConcurrentKafkaListenerContainerFactory<>();

        factory.setConsumerFactory(consumerFactory);
        factory.setConcurrency(3);
        factory.setCommonErrorHandler(errorHandler);

        return factory;
    }

    /**
     * Defines error handling behavior for Kafka listeners, including retry logic
     * and dead-letter routing.
     */
    @Bean
    public DefaultErrorHandler errorHandler(DeadLetterPublishingRecoverer recoverer) {

        FixedBackOff backOff = new FixedBackOff(2000L, 3); // 3 retries, 2s delay

        return new DefaultErrorHandler(recoverer, backOff);
    }

    /**
     * Publishes failed Kafka records to a Dead Letter Topic (DLT) after all retry
     * attempts have been exhausted.
     */
    @Bean
    public DeadLetterPublishingRecoverer deadLetterPublishingRecoverer(KafkaTemplate<String, Object> kafkaTemplate) {
        return new DeadLetterPublishingRecoverer(
                kafkaTemplate,
                (record, ex) -> new TopicPartition(record.topic() + ".DLT", record.partition())
        );
    }

    // Used to publish to DLT
    @Bean
    public ProducerFactory<String, Object> producerFactory() {
        Map<String, Object> config = new HashMap<>();

        config.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        config.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, org.apache.kafka.common.serialization.StringSerializer.class);
        config.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JacksonJsonSerializer.class);
        config.put(JacksonJsonSerializer.ADD_TYPE_INFO_HEADERS, true);

        return new DefaultKafkaProducerFactory<>(config);
    }

    @Bean
    public KafkaTemplate<String, Object> kafkaTemplate(ProducerFactory<String, Object> producerFactory) {
        return new KafkaTemplate<>(producerFactory);
    }
}
