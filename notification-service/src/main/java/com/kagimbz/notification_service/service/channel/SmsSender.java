package com.kagimbz.notification_service.service.channel;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * SMS sender - currently a simulation that logs to the console.
 */
@Slf4j
@Service
public class SmsSender implements ChannelSender {

    @Value("${kopa-flow.sms.enabled:false}")
    private boolean smsEnabled;

    /**
     * Sends an SMS to the given phone number.
     *
     * @param to   phone number (e.g. +254700000001)
     * @param body SMS message body
     */
    public void send(String to, String body) {
        if (!smsEnabled) {
            log.info("===================================================");
            log.info("||   [SMS SIMULATION]");
            log.info("||   To   : {}", to);
            log.info("||   Body : {}", body);
            log.info("===================================================");
            return;
        }

        throw new UnsupportedOperationException("Real SMS sending not yet configured. Set kopa-flow.sms.enabled=false for simulation.");
    }
}
