package com.kagimbz.notification_service.service.channel;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Push notification sender - currently a simulation.
*/
@Slf4j
@Service
public class PushSender implements ChannelSender {

    @Value("${kopa-flow.push.enabled:false}")
    private boolean pushEnabled;

    /**
     * Sends a push notification.
     *
     * @param deviceTokenOrCustomerId FCM token or customer ID (for demo purposes)
     * @param message                 notification message text
     */
    public void send(String deviceTokenOrCustomerId, String message) {
        if (!pushEnabled) {
            log.info("===================================================");
            log.info("||   [PUSH NOTIFICATION SIMULATION]");
            log.info("||   Target  : customerId/token = {}", deviceTokenOrCustomerId);
            log.info("||   Message : {}", message);
            log.info("===================================================");
            return;
        }

        throw new UnsupportedOperationException("Real push sending not yet configured. Set kopa-flow.push.enabled=false for simulation.");
    }
}
