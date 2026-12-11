package com.example.drmayday.features.notification.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.SecurityUtils;
import com.example.drmayday.entity.DeviceToken;
import com.example.drmayday.entity.Notification;
import com.example.drmayday.entity.UserAccount;
import com.example.drmayday.entity.UserNotificationSetting;
import com.example.drmayday.features.notification.dto.CreateNotificationRequest;
import com.example.drmayday.features.notification.dto.DeviceTokenRequest;
import com.example.drmayday.features.notification.dto.DeviceTokenResponse;
import com.example.drmayday.features.notification.dto.NotificationItemResponse;
import com.example.drmayday.features.notification.dto.NotificationPageResponse;
import com.example.drmayday.features.notification.dto.NotificationSettingsRequest;
import com.example.drmayday.features.notification.dto.NotificationSettingsResponse;
import com.example.drmayday.features.notification.service.NotificationService;
import com.example.drmayday.features.notification.service.PushNotificationSender;
import com.example.drmayday.repository.DeviceTokenRepository;
import com.example.drmayday.repository.NotificationRepository;
import com.example.drmayday.repository.UserAccountRepository;
import com.example.drmayday.repository.UserNotificationSettingRepository;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

@Service
public class NotificationServiceImpl implements NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationServiceImpl.class);

    private static final int MAX_FCM_TOKEN_LENGTH = 512;
    private static final int MAX_TITLE_LENGTH = 255;
    private static final int MAX_REFERENCE_ID_LENGTH = 150;
    private static final int MAX_PAGE_LIMIT = 100;
    private static final String UAS7_REFERENCE_PREFIX = "uas7:";
    private static final Set<String> VALID_DEVICE_TYPES = Set.of("android", "ios");
    private static final Set<String> VALID_NOTIFICATION_TYPES = Set.of("appointment", "lab_result", "general");

    private final DeviceTokenRepository deviceTokenRepository;
    private final NotificationRepository notificationRepository;
    private final PushNotificationSender pushNotificationSender;
    private final @Nullable UserNotificationSettingRepository userNotificationSettingRepository;
    private final @Nullable UserAccountRepository userAccountRepository;
    private final @Nullable TransactionTemplate requiresNewTx;

    public NotificationServiceImpl(DeviceTokenRepository deviceTokenRepository,
                                   NotificationRepository notificationRepository,
                                   PushNotificationSender pushNotificationSender) {
        this(deviceTokenRepository, notificationRepository, pushNotificationSender, null, null, null);
    }

    public NotificationServiceImpl(DeviceTokenRepository deviceTokenRepository,
                                   NotificationRepository notificationRepository,
                                   PushNotificationSender pushNotificationSender,
                                   @Nullable UserNotificationSettingRepository userNotificationSettingRepository,
                                   @Nullable UserAccountRepository userAccountRepository) {
        this(deviceTokenRepository, notificationRepository, pushNotificationSender,
                userNotificationSettingRepository, userAccountRepository, null);
    }

    @Autowired
    public NotificationServiceImpl(DeviceTokenRepository deviceTokenRepository,
                                   NotificationRepository notificationRepository,
                                   PushNotificationSender pushNotificationSender,
                                   @Nullable UserNotificationSettingRepository userNotificationSettingRepository,
                                   @Nullable UserAccountRepository userAccountRepository,
                                   @Nullable PlatformTransactionManager transactionManager) {
        this.deviceTokenRepository = deviceTokenRepository;
        this.notificationRepository = notificationRepository;
        this.pushNotificationSender = pushNotificationSender;
        this.userNotificationSettingRepository = userNotificationSettingRepository;
        this.userAccountRepository = userAccountRepository;
        if (transactionManager != null) {
            TransactionTemplate template = new TransactionTemplate(transactionManager);
            template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            this.requiresNewTx = template;
        } else {
            this.requiresNewTx = null;
        }
    }

    @Override
    public DeviceTokenResponse registerDeviceToken(DeviceTokenRequest request) {
        if (request == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu thông tin đăng ký thiết bị");
        }
        String fcmToken = trimToNull(request.getFcmToken());
        if (fcmToken == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu tham số bắt buộc: fcm_token");
        }
        if (fcmToken.length() > MAX_FCM_TOKEN_LENGTH) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "fcm_token không được vượt quá " + MAX_FCM_TOKEN_LENGTH + " ký tự");
        }

        String deviceType = trimToNull(request.getDeviceType());
        if (deviceType == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu tham số bắt buộc: device_type");
        }
        if (!VALID_DEVICE_TYPES.contains(deviceType)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "device_type không hợp lệ, chỉ chấp nhận android hoặc ios");
        }

        Long accountId = SecurityUtils.getCurrentUserId();
        DeviceToken saved;
        try {
            saved = executeInNewTx(() -> upsertDeviceTokenOnce(accountId, fcmToken, deviceType));
        } catch (DataIntegrityViolationException ex) {
            saved = executeInNewTx(() -> recoverFromDeviceTokenConflict(accountId, fcmToken, deviceType, ex));
        }

        return DeviceTokenResponse.builder()
                .fcmToken(saved.getFcmToken())
                .deviceType(saved.getDeviceType())
                .build();
    }

    @Override
    public void unregisterDeviceToken(String fcmToken) {
        String normalizedToken = trimToNull(fcmToken);
        if (normalizedToken == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "FCM token không được để trống");
        }
        if (normalizedToken.length() > MAX_FCM_TOKEN_LENGTH) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "FCM token không được vượt quá " + MAX_FCM_TOKEN_LENGTH + " ký tự");
        }
        Long accountId = SecurityUtils.getCurrentUserId();
        executeInNewTxVoid(() -> deviceTokenRepository.deleteByAccountIdAndFcmToken(accountId, normalizedToken));
    }

    @Override
    @Transactional(readOnly = true)
    public NotificationPageResponse getNotifications(int page, int limit) {
        if (page < 1 || limit < 1 || limit > MAX_PAGE_LIMIT) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "Tham số phân trang page phải >= 1 và limit phải từ 1 đến 100");
        }

        Long accountId = SecurityUtils.getCurrentUserId();
        Pageable pageable = PageRequest.of(page - 1, limit);
        Page<Notification> notificationPage =
                notificationRepository.findByAccountIdOrderByCreatedAtDescNotificationIdDesc(accountId, pageable);

        List<NotificationItemResponse> items = notificationPage.getContent().stream()
                .map(this::toItemResponse)
                .toList();

        return NotificationPageResponse.builder()
                .items(items)
                .page(page)
                .limit(limit)
                .totalRecords(notificationPage.getTotalElements())
                .totalPages(notificationPage.getTotalPages())
                .build();
    }

    @Override
    @Transactional
    public NotificationItemResponse markAsRead(String notificationId) {
        Notification notification = findOwnedNotificationOrThrow(notificationId);
        if (!Boolean.TRUE.equals(notification.getIsRead())) {
            notification.setIsRead(true);
            notification.setUpdatedAt(OffsetDateTime.now());
            notification = notificationRepository.saveAndFlush(notification);
        }
        return toItemResponse(notification);
    }

    @Override
    @Transactional
    public void deleteNotification(String notificationId) {
        Notification notification = findOwnedNotificationOrThrow(notificationId);
        notificationRepository.delete(notification);
    }

    @Override
    public NotificationItemResponse createNotification(CreateNotificationRequest request) {
        if (request == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu thông tin tạo thông báo");
        }

        Long targetAccountId = resolveTargetAccountId(request);
        return createAndPushNotification(
                targetAccountId,
                request.getTitle(),
                request.getBody(),
                request.getType(),
                request.getReferenceId()
        );
    }

    @Override
    public NotificationItemResponse createAndPushNotification(
            Long accountId,
            String title,
            String body,
            String type,
            String referenceId) {
        if (accountId == null || accountId <= 0) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu tham số bắt buộc: accountId");
        }
        String normalizedTitle = trimToNull(title);
        if (normalizedTitle == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu tham số bắt buộc: title");
        }
        if (normalizedTitle.length() > MAX_TITLE_LENGTH) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "title không được vượt quá " + MAX_TITLE_LENGTH + " ký tự");
        }

        String normalizedBody = trimToNull(body);
        if (normalizedBody == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu tham số bắt buộc: body");
        }

        String normalizedType = trimToNull(type);
        if (normalizedType == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu tham số bắt buộc: type");
        }
        if (!VALID_NOTIFICATION_TYPES.contains(normalizedType)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "type không hợp lệ, chỉ chấp nhận appointment, lab_result hoặc general");
        }

        String normalizedRef = trimToNull(referenceId);
        if (normalizedRef != null && normalizedRef.length() > MAX_REFERENCE_ID_LENGTH) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "reference_id không được vượt quá " + MAX_REFERENCE_ID_LENGTH + " ký tự");
        }

        UserNotificationSetting settings = loadSettingOrDefault(accountId);
        if (isUas7Reminder(normalizedRef) && !Boolean.TRUE.equals(settings.getUas7ReminderEnabled())) {
            log.debug("Skipping UAS7 reminder notification & push for accountId={} (uas7_reminder_enabled=false)",
                    accountId);
            return null;
        }

        Notification saved = executeInNewTx(() -> {
            OffsetDateTime now = OffsetDateTime.now();
            return notificationRepository.saveAndFlush(Notification.builder()
                    .accountId(accountId)
                    .title(normalizedTitle)
                    .body(normalizedBody)
                    .notificationType(normalizedType)
                    .referenceId(normalizedRef)
                    .isRead(false)
                    .createdAt(now)
                    .updatedAt(now)
                    .build());
        });

        boolean pushAllowed = isPushAllowed(normalizedType, normalizedRef, settings);
        if (pushAllowed) {
            List<DeviceToken> rawTokens = deviceTokenRepository.findByAccountId(accountId);
            List<DeviceToken> safeTokens = rawTokens != null ? rawTokens : List.of();
            boolean soundEnabled = Boolean.TRUE.equals(settings.getSoundEnabled());
            try {
                pushNotificationSender.sendPush(accountId, safeTokens, saved, soundEnabled);
            } catch (Exception ex) {
                log.warn("Failed to dispatch push notification [notificationId={}, accountId={}]: {}",
                        saved.getNotificationId(), accountId, ex.getMessage());
            }
        } else {
            log.debug("Saved notificationId={} to inbox for accountId={}, skipped push (type={} disabled by user setting)",
                    saved.getNotificationId(), accountId, normalizedType);
        }

        return toItemResponse(saved);
    }

    @Override
    public NotificationItemResponse createAndDispatchNotification(
            Long accountId,
            String title,
            String body,
            String type,
            String referenceId) {
        return createAndPushNotification(accountId, title, body, type, referenceId);
    }

    @Override
    @Transactional(readOnly = true)
    public NotificationSettingsResponse getNotificationSettings() {
        Long accountId = SecurityUtils.getCurrentUserId();
        return toSettingsResponse(loadSettingOrDefault(accountId));
    }

    @Override
    public NotificationSettingsResponse updateNotificationSettings(NotificationSettingsRequest request) {
        if (request == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu thông tin cài đặt thông báo");
        }
        Long accountId = SecurityUtils.getCurrentUserId();
        UserNotificationSetting saved;
        try {
            saved = executeInNewTx(() -> upsertSettingOnce(accountId, request));
        } catch (DataIntegrityViolationException ex) {
            saved = executeInNewTx(() -> recoverFromSettingConflict(accountId, request, ex));
        }
        return toSettingsResponse(saved);
    }

    private Long resolveTargetAccountId(CreateNotificationRequest request) {
        Long accountId = request.getAccountId();
        Long userId = request.getUserId();
        if (accountId != null && userId != null && !Objects.equals(accountId, userId)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "account_id và user_id không được xung đột nhau");
        }

        Long resolvedAccountId = accountId != null ? accountId : userId;
        if (resolvedAccountId != null) {
            if (resolvedAccountId <= 0) {
                throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "account_id phải là số nguyên dương");
            }
            if (userAccountRepository != null && userAccountRepository.findById(resolvedAccountId).isEmpty()) {
                throw new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy tài khoản người dùng: " + resolvedAccountId);
            }
            return resolvedAccountId;
        }

        Long personId = request.getPersonId();
        if (personId == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    "Thiếu tham số bắt buộc: account_id hoặc person_id");
        }
        if (personId <= 0) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "person_id phải là số nguyên dương");
        }
        if (userAccountRepository == null) {
            throw new AppException(ErrorCode.SLIDE_NOT_FOUND,
                    "Không tìm thấy tài khoản cho person_id: " + personId);
        }

        UserAccount account = userAccountRepository.findByPerson_PersonId(personId)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy tài khoản cho person_id: " + personId));
        if (account.getAccountId() == null) {
            throw new AppException(ErrorCode.SLIDE_NOT_FOUND,
                    "Không tìm thấy tài khoản cho person_id: " + personId);
        }
        return account.getAccountId();
    }

    private UserNotificationSetting loadSettingOrDefault(Long accountId) {
        if (userNotificationSettingRepository == null || accountId == null) {
            return defaultSetting(accountId);
        }
        return userNotificationSettingRepository.findByAccountId(accountId)
                .orElseGet(() -> defaultSetting(accountId));
    }

    private static UserNotificationSetting defaultSetting(Long accountId) {
        return UserNotificationSetting.builder()
                .accountId(accountId)
                .appointmentReminderEnabled(true)
                .labResultEnabled(true)
                .uas7ReminderEnabled(true)
                .soundEnabled(true)
                .build();
    }

    private UserNotificationSetting upsertSettingOnce(Long accountId, NotificationSettingsRequest request) {
        if (userNotificationSettingRepository == null) {
            throw new AppException(ErrorCode.INTERNAL_SERVER_ERROR, "Thiếu repository cài đặt thông báo");
        }
        UserNotificationSetting setting = userNotificationSettingRepository.findByAccountId(accountId)
                .orElseGet(() -> defaultSetting(accountId));
        applySettingsUpdate(setting, request);
        return userNotificationSettingRepository.saveAndFlush(setting);
    }

    private UserNotificationSetting recoverFromSettingConflict(Long accountId,
                                                               NotificationSettingsRequest request,
                                                               DataIntegrityViolationException cause) {
        if (userNotificationSettingRepository != null) {
            Optional<UserNotificationSetting> winnerOpt = userNotificationSettingRepository.findByAccountId(accountId);
            if (winnerOpt.isPresent()) {
                UserNotificationSetting winner = winnerOpt.get();
                applySettingsUpdate(winner, request);
                return userNotificationSettingRepository.saveAndFlush(winner);
            }
        }
        if (isAccountForeignKeyViolation(cause)) {
            throw new AppException(ErrorCode.USER_ACCOUNT_NOT_FOUND);
        }
        throw cause;
    }

    private static void applySettingsUpdate(UserNotificationSetting setting, NotificationSettingsRequest request) {
        if (request.getAppointmentReminderEnabled() != null) {
            setting.setAppointmentReminderEnabled(request.getAppointmentReminderEnabled());
        }
        if (request.getLabResultEnabled() != null) {
            setting.setLabResultEnabled(request.getLabResultEnabled());
        }
        if (request.getUas7ReminderEnabled() != null) {
            setting.setUas7ReminderEnabled(request.getUas7ReminderEnabled());
        }
        if (request.getSoundEnabled() != null) {
            setting.setSoundEnabled(request.getSoundEnabled());
        }
        setting.setUpdatedAt(OffsetDateTime.now());
    }

    private static boolean isUas7Reminder(@Nullable String referenceId) {
        return referenceId != null && referenceId.startsWith(UAS7_REFERENCE_PREFIX);
    }

    private static boolean isPushAllowed(String type,
                                         @Nullable String referenceId,
                                         UserNotificationSetting settings) {
        if (isUas7Reminder(referenceId)) {
            return Boolean.TRUE.equals(settings.getUas7ReminderEnabled());
        }
        return switch (type) {
            case "lab_result" -> Boolean.TRUE.equals(settings.getLabResultEnabled());
            case "appointment" -> Boolean.TRUE.equals(settings.getAppointmentReminderEnabled());
            default -> true;
        };
    }

    private DeviceToken upsertDeviceTokenOnce(Long accountId, String fcmToken, String deviceType) {
        // Unbind this physical FCM token from any previous account on a shared device
        deviceTokenRepository.deleteByFcmTokenAndAccountIdNot(fcmToken, accountId);

        OffsetDateTime now = OffsetDateTime.now();
        Optional<DeviceToken> existingOpt = deviceTokenRepository.findByAccountIdAndFcmToken(accountId, fcmToken);
        if (existingOpt.isPresent()) {
            DeviceToken existing = existingOpt.get();
            existing.setDeviceType(deviceType);
            existing.setUpdatedAt(now);
            return deviceTokenRepository.saveAndFlush(existing);
        }

        return deviceTokenRepository.saveAndFlush(DeviceToken.builder()
                .accountId(accountId)
                .fcmToken(fcmToken)
                .deviceType(deviceType)
                .createdAt(now)
                .updatedAt(now)
                .build());
    }

    private DeviceToken recoverFromDeviceTokenConflict(Long accountId,
                                                       String fcmToken,
                                                       String deviceType,
                                                       DataIntegrityViolationException cause) {
        Optional<DeviceToken> winnerOpt = deviceTokenRepository.findByAccountIdAndFcmToken(accountId, fcmToken);
        if (winnerOpt.isPresent()) {
            DeviceToken winner = winnerOpt.get();
            winner.setDeviceType(deviceType);
            winner.setUpdatedAt(OffsetDateTime.now());
            return deviceTokenRepository.saveAndFlush(winner);
        }

        if (isAccountForeignKeyViolation(cause)) {
            throw new AppException(ErrorCode.USER_ACCOUNT_NOT_FOUND);
        }
        throw cause;
    }

    private static boolean isAccountForeignKeyViolation(DataIntegrityViolationException cause) {
        String msg = cause.getMostSpecificCause() != null && cause.getMostSpecificCause().getMessage() != null
                ? cause.getMostSpecificCause().getMessage().toLowerCase(Locale.ROOT)
                : (cause.getMessage() != null ? cause.getMessage().toLowerCase(Locale.ROOT) : "");
        return msg.contains("fk_device_tokens_taikhoan")
                || msg.contains("user_notification_settings_ma_tai_khoan_fkey")
                || msg.contains("foreign key");
    }

    private <T> T executeInNewTx(Supplier<T> action) {
        if (requiresNewTx != null) {
            return Objects.requireNonNull(requiresNewTx.execute(status -> action.get()));
        }
        return action.get();
    }

    private void executeInNewTxVoid(Runnable action) {
        if (requiresNewTx != null) {
            requiresNewTx.executeWithoutResult(status -> action.run());
            return;
        }
        action.run();
    }

    private Notification findOwnedNotificationOrThrow(String rawNotificationId) {
        Long parsedId = parsePositiveId(rawNotificationId);
        Notification notification = notificationRepository.findById(parsedId)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy thông báo: " + parsedId));

        Long currentAccountId = SecurityUtils.getCurrentUserId();
        if (!Objects.equals(notification.getAccountId(), currentAccountId)) {
            throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                    "Không có quyền thao tác trên thông báo của tài khoản khác");
        }
        return notification;
    }

    private NotificationItemResponse toItemResponse(Notification notification) {
        return NotificationItemResponse.builder()
                .id(String.valueOf(notification.getNotificationId()))
                .title(notification.getTitle())
                .body(notification.getBody())
                .type(notification.getNotificationType())
                .referenceId(notification.getReferenceId())
                .isRead(Boolean.TRUE.equals(notification.getIsRead()))
                .createdAt(notification.getCreatedAt())
                .build();
    }

    private NotificationSettingsResponse toSettingsResponse(UserNotificationSetting setting) {
        return NotificationSettingsResponse.builder()
                .appointmentReminderEnabled(Boolean.TRUE.equals(setting.getAppointmentReminderEnabled()))
                .labResultEnabled(Boolean.TRUE.equals(setting.getLabResultEnabled()))
                .uas7ReminderEnabled(Boolean.TRUE.equals(setting.getUas7ReminderEnabled()))
                .soundEnabled(Boolean.TRUE.equals(setting.getSoundEnabled()))
                .build();
    }

    private static Long parsePositiveId(String rawId) {
        String trimmed = trimToNull(rawId);
        if (trimmed != null) {
            try {
                long parsed = Long.parseLong(trimmed);
                if (parsed > 0) {
                    return parsed;
                }
            } catch (NumberFormatException ignored) {
                // Fall through to unified SLIDE_NOT_FOUND
            }
        }
        throw new AppException(ErrorCode.SLIDE_NOT_FOUND, "Không tìm thấy thông báo: " + rawId);
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
