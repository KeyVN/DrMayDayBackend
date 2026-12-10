package com.example.drmayday.features.notification.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.notification.dto.CreateNotificationRequest;
import com.example.drmayday.features.notification.dto.NotificationItemResponse;
import com.example.drmayday.features.notification.dto.NotificationPageResponse;
import com.example.drmayday.features.notification.service.NotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Slide endpoints `notif01`–`notif04` and `SLIDE 10` under `/api/v1/notifications`.
 */
@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<NotificationPageResponse>> getNotifications(
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "limit", required = false) Integer limit,
            @RequestParam(name = "size", required = false) Integer size) {
        int resolvedLimit = limit != null ? limit : (size != null ? size : 20);
        return ResponseEntity.ok(BaseResponse.ok(notificationService.getNotifications(page, resolvedLimit)));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'BAC_SI', 'DOCTOR')")
    public ResponseEntity<BaseResponse<NotificationItemResponse>> createNotification(
            @Valid @RequestBody CreateNotificationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created(notificationService.createNotification(request)));
    }

    @PutMapping("/{id}/read")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<NotificationItemResponse>> markAsRead(
            @PathVariable("id") String id) {
        return ResponseEntity.ok(BaseResponse.ok(notificationService.markAsRead(id)));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<Void>> deleteNotification(
            @PathVariable("id") String id) {
        notificationService.deleteNotification(id);
        return ResponseEntity.ok(BaseResponse.ok());
    }
}
