package com.kagimbz.notification_service.service.channel;

/**
 * Strategy interface for notification channel senders.
 *
 * Each implementation handles one delivery channel.
 * The NotificationService selects the right sender at runtime
 * based on the channel value in the incoming event.
 */
public interface ChannelSender {
}