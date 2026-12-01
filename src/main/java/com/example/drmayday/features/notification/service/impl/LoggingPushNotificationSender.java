package com.example.drmayday.features.notification.service.impl;

import com.example.drmayday.entity.DeviceToken;
import com.example.drmayday.entity.Notification;
import com.example.drmayday.features.notification.service.PushNotificationSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Default safe no-op/logging PushNotificationSender when live FCM credentials are not enabled.
 */
@Component
public class LoggingPushNotificationSender implements PushNotificationSender {

    private static final Logger log = LoggerFactory.getLogger(LoggingPushNotificationSender.class);

    private final boolean fcmEnabled;

    public LoggingPushNotificationSender(@Value("${app.fcm.enabled:false}") boolean fcmEnabled) {
        this.fcmEnabled = fcmEnabled;
        if (fcmEnabled) {
            log.warn("[FCM-Config] app.fcm.enabled=true but no live FCM adapter is configured; "
                    + "falling back to LoggingPushNotificationSender (no network push will be sent).");
        }
    }

    @Override
    public void sendPush(Long accountId, List<DeviceToken> deviceTokens, Notification notification) {
        int tokenCount = deviceTokens == null ? 0 : deviceTokens.size();
        Long notificationId = notification != null ? notification.getNotificationId() : null;
        String type = notification != null ? notification.getNotificationType() : null;
        String referenceId = notification != null ? notification.getReferenceId() : null;

        if (fcmEnabled) {
            log.warn(
                    "[FCM-Fallback MISCONFIGURED fcmEnabled=true] Live FCM adapter missing; simulated push for accountId={}, notificationId={}, type={}, referenceId={}, tokenCount={}",
                    accountId, notificationId, type, referenceId, tokenCount
            );
            return;
        }

        log.info(
                "[FCM-Fallback fcmEnabled=false] Push simulated for accountId={}, notificationId={}, type={}, referenceId={}, tokenCount={}",
                accountId, notificationId, type, referenceId, tokenCount
        );
    }
}
