package com.example.drmayday.features.notification.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.notification.dto.NotificationSettingsRequest;
import com.example.drmayday.features.notification.dto.NotificationSettingsResponse;
import com.example.drmayday.features.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints for reading and updating per-account notification preferences (`user_notification_settings`).
 */
@RestController
@RequestMapping("/api/v1/notification-settings")
@RequiredArgsConstructor
public class NotificationSettingsController {

    private final NotificationService notificationService;

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<NotificationSettingsResponse>> getNotificationSettings() {
        return ResponseEntity.ok(BaseResponse.ok(notificationService.getNotificationSettings()));
    }

    @PutMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<NotificationSettingsResponse>> updateNotificationSettings(
            @RequestBody(required = false) NotificationSettingsRequest request) {
        return ResponseEntity.ok(BaseResponse.ok(notificationService.updateNotificationSettings(request)));
    }
}
