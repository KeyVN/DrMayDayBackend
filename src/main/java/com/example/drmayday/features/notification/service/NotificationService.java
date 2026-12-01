package com.example.drmayday.features.notification.service;

import com.example.drmayday.features.notification.dto.DeviceTokenRequest;
import com.example.drmayday.features.notification.dto.DeviceTokenResponse;
import com.example.drmayday.features.notification.dto.NotificationItemResponse;
import com.example.drmayday.features.notification.dto.NotificationPageResponse;

public interface NotificationService {

    DeviceTokenResponse registerDeviceToken(DeviceTokenRequest request);

    NotificationPageResponse getNotifications(int page, int limit);

    NotificationItemResponse markAsRead(String notificationId);

    void deleteNotification(String notificationId);

    NotificationItemResponse createAndDispatchNotification(
            Long accountId,
            String title,
            String body,
            String type,
            String referenceId
    );
}
