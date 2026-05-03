package com.kagimbz.loan_service.config;

import com.kagimbz.common_lib.event.LoanNotificationEvent;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.support.serializer.JacksonJsonSerializer;

import java.util.HashMap;
import java.util.Map;

/**
 * Configures the Kafka producer used by ExternalServiceClient to publish
 * LoanNotificationEvent messages to the "loan-events" topic.
 *
 * Json serializer converts the Java object to JSON automatically.
 * The consumer on the notification-service side uses Json deserializer
 * with the same type mapping to reconstruct it.
 */
@Configuration
public class KafkaProducerConfig {

    @Value("${spring.kafka.bootstrap-servers:localhost:9092}")
    private String bootstrapServers;

    @Value("${kopa-flow.kafka.topic:loan-events}")
    private String loanEventsTopic;

    @Bean
    public ProducerFactory<String, LoanNotificationEvent> producerFactory() {
        Map<String, Object> config = new HashMap<>();

        // Kafka broker address
        config.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);

        // Key serializer - we use loanId as the message key for partition ordering
        config.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);

        // Value serializer - serializes LoanNotificationEvent to JSON
        config.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JacksonJsonSerializer.class);

        /*
        Ensures the full class name is embedded in the Kafka message header,
        which the consumer uses to deserialize back to the correct type
        */
        config.put(JacksonJsonSerializer.ADD_TYPE_INFO_HEADERS, true);

        // No duplicate messages on retries
        config.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);

        config.put(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION, 5);

        // All in-sync replicas must acknowledge before success
        config.put(ProducerConfig.ACKS_CONFIG, "all");

        // Retry until timeout on transient failures
        config.put(ProducerConfig.RETRIES_CONFIG, Integer.MAX_VALUE);

        config.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, 120000);

        return new DefaultKafkaProducerFactory<>(config);
    }

    @Bean
    public KafkaTemplate<String, LoanNotificationEvent> kafkaTemplate() {
        return new KafkaTemplate<>(producerFactory());
    }

    @Bean
    public NewTopic loanEventsTopic() {
        return TopicBuilder.name(loanEventsTopic)
                .partitions(3)
                .replicas(1)
                .build();
    }
}
