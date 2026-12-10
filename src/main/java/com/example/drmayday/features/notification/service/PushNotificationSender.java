package com.example.drmayday.features.notification.service;

import com.example.drmayday.entity.DeviceToken;
import com.example.drmayday.entity.Notification;

import java.util.List;

/**
 * Infrastructure port for dispatching push notifications (FCM or fallback logger).
 */
public interface PushNotificationSender {

    void sendPush(Long accountId, List<DeviceToken> deviceTokens, Notification notification);

    default void sendPush(Long accountId, List<DeviceToken> deviceTokens, Notification notification, boolean soundEnabled) {
        sendPush(accountId, deviceTokens, notification);
    }
}
