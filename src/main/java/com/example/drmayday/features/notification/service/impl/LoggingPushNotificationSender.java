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
 * Default safe no-op/logging PushNotificationSender when live FCM credentials are not enabled or invalid.
 */
@Component
public class LoggingPushNotificationSender implements PushNotificationSender {

    private static final Logger log = LoggerFactory.getLogger(LoggingPushNotificationSender.class);

    private final boolean fcmEnabled;

    public LoggingPushNotificationSender(@Value("${app.fcm.enabled:false}") boolean fcmEnabled) {
        this.fcmEnabled = fcmEnabled;
    }

    @Override
    public void sendPush(Long accountId, List<DeviceToken> deviceTokens, Notification notification) {
        sendPush(accountId, deviceTokens, notification, true);
    }

    @Override
    public void sendPush(Long accountId,
                         List<DeviceToken> deviceTokens,
                         Notification notification,
                         boolean soundEnabled) {
        int tokenCount = deviceTokens == null ? 0 : deviceTokens.size();
        Long notificationId = notification != null ? notification.getNotificationId() : null;
        String type = notification != null ? notification.getNotificationType() : null;
        String referenceId = notification != null ? notification.getReferenceId() : null;

        if (fcmEnabled) {
            log.warn(
                    "[FCM-Fallback fcmEnabled=true] Live FCM unavailable/misconfigured; simulated push for accountId={}, notificationId={}, type={}, referenceId={}, soundEnabled={}, tokenCount={}",
                    accountId, notificationId, type, referenceId, soundEnabled, tokenCount
            );
            return;
        }

        log.info(
                "[FCM-Fallback fcmEnabled=false] Push simulated for accountId={}, notificationId={}, type={}, referenceId={}, soundEnabled={}, tokenCount={}",
                accountId, notificationId, type, referenceId, soundEnabled, tokenCount
        );
    }
}
