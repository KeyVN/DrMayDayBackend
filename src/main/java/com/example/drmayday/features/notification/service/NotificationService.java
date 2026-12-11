package com.example.drmayday.features.notification.service;

import com.example.drmayday.features.notification.dto.CreateNotificationRequest;
import com.example.drmayday.features.notification.dto.DeviceTokenRequest;
import com.example.drmayday.features.notification.dto.DeviceTokenResponse;
import com.example.drmayday.features.notification.dto.NotificationItemResponse;
import com.example.drmayday.features.notification.dto.NotificationPageResponse;
import com.example.drmayday.features.notification.dto.NotificationSettingsRequest;
import com.example.drmayday.features.notification.dto.NotificationSettingsResponse;

public interface NotificationService {

    DeviceTokenResponse registerDeviceToken(DeviceTokenRequest request);

    void unregisterDeviceToken(String fcmToken);

    NotificationPageResponse getNotifications(int page, int limit);

    NotificationItemResponse markAsRead(String notificationId);

    void deleteNotification(String notificationId);

    NotificationItemResponse createNotification(CreateNotificationRequest request);

    NotificationItemResponse createAndPushNotification(
            Long accountId,
            String title,
            String body,
            String type,
            String referenceId
    );

    NotificationItemResponse createAndDispatchNotification(
            Long accountId,
            String title,
            String body,
            String type,
            String referenceId
    );

    NotificationSettingsResponse getNotificationSettings();

    NotificationSettingsResponse updateNotificationSettings(NotificationSettingsRequest request);
}
