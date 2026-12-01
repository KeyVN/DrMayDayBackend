package com.example.drmayday.features.notification.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.notification.dto.DeviceTokenRequest;
import com.example.drmayday.features.notification.dto.DeviceTokenResponse;
import com.example.drmayday.features.notification.service.NotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Slide endpoint `token01` (`POST /api/v1/device-tokens`) for registering or updating FCM device tokens.
 */
@RestController
@RequestMapping("/api/v1/device-tokens")
@RequiredArgsConstructor
public class DeviceTokenController {

    private final NotificationService notificationService;

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<DeviceTokenResponse>> registerDeviceToken(
            @Valid @RequestBody DeviceTokenRequest request) {
        return ResponseEntity.ok(BaseResponse.ok(notificationService.registerDeviceToken(request)));
    }
}
