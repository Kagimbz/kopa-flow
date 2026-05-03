package com.kagimbz.notification_service.repository;

import com.kagimbz.common_lib.enums.notification.NotificationChannel;
import com.kagimbz.common_lib.enums.notification.NotificationEventType;
import com.kagimbz.notification_service.model.NotificationTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/** Spring Data JPA repository for NotificationTemplate. */
@Repository
public interface NotificationTemplateRepository extends JpaRepository<NotificationTemplate, Long> {

    /** Find notification template by event type and channel. */
    Optional<NotificationTemplate> findByEventTypeAndChannelAndActiveTrue(
            NotificationEventType eventType,
            NotificationChannel channel
    );

    /** Find all notification templates for the provided event type. */
    List<NotificationTemplate> findByEventType(NotificationEventType eventType);

    /** Find all active notification templates. */
    List<NotificationTemplate> findByActiveTrue();
}
