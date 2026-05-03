package com.kagimbz.common_lib.enums.notification;

/**
 * Status of dispatched (or attempted) notifications.
 *
 * SENT    - delivered successfully to the channel.
 * FAILED  - delivery failed.
 * SKIPPED - no matching active template found.
 */
public enum NotificationLogStatus {
    SENT,
    FAILED,
    SKIPPED
}
