package com.example.drmayday.features.notification.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.UserPrincipal;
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
import com.example.drmayday.features.notification.service.PushNotificationSender;
import com.example.drmayday.repository.DeviceTokenRepository;
import com.example.drmayday.repository.NotificationRepository;
import com.example.drmayday.repository.UserAccountRepository;
import com.example.drmayday.repository.UserNotificationSettingRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceImplTest {

    @Mock
    private DeviceTokenRepository deviceTokenRepository;

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private PushNotificationSender pushNotificationSender;

    @Mock
    private UserNotificationSettingRepository userNotificationSettingRepository;

    @Mock
    private UserAccountRepository userAccountRepository;

    @InjectMocks
    private NotificationServiceImpl notificationService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(Long userId, Long personId, String roleName) {
        UserPrincipal principal = UserPrincipal.create(userId, personId, "0912345678", roleName);
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Nested
    @DisplayName("SLICE_1_REGISTER_DEVICE_TOKEN")
    class RegisterDeviceTokenTests {

        @Test
        @DisplayName("Inserts new DeviceToken keyed by SecurityUtils.getCurrentUserId() (not personId)")
        void registerDeviceToken_newToken_insertsUsingAccountId() {
            authenticateAs(50L, 9L, "benh_nhan");
            when(deviceTokenRepository.findByAccountIdAndFcmToken(50L, "tok_new"))
                    .thenReturn(Optional.empty());
            when(deviceTokenRepository.saveAndFlush(any(DeviceToken.class)))
                    .thenAnswer(inv -> inv.getArgument(0));

            DeviceTokenResponse res = notificationService.registerDeviceToken(
                    DeviceTokenRequest.builder()
                            .fcmToken("  tok_new  ")
                            .deviceType("android")
                            .build()
            );

            assertThat(res.getFcmToken()).isEqualTo("tok_new");
            assertThat(res.getDeviceType()).isEqualTo("android");

            ArgumentCaptor<DeviceToken> captor = ArgumentCaptor.forClass(DeviceToken.class);
            verify(deviceTokenRepository).saveAndFlush(captor.capture());
            assertThat(captor.getValue().getAccountId()).isEqualTo(50L);
            assertThat(captor.getValue().getFcmToken()).isEqualTo("tok_new");
            assertThat(captor.getValue().getDeviceType()).isEqualTo("android");
            verify(deviceTokenRepository).deleteByFcmTokenAndAccountIdNot("tok_new", 50L);
        }

        @Test
        @DisplayName("Shared-device safety: unbinds fcm_token from previous accounts and accepts 512-char token after trim")
        void registerDeviceToken_sharedDeviceAndTrimmed512Length_unbindsOtherAccounts() {
            authenticateAs(50L, 9L, "benh_nhan");
            String maxLenToken = "a".repeat(512);
            when(deviceTokenRepository.findByAccountIdAndFcmToken(50L, maxLenToken))
                    .thenReturn(Optional.empty());
            when(deviceTokenRepository.saveAndFlush(any(DeviceToken.class)))
                    .thenAnswer(inv -> inv.getArgument(0));

            DeviceTokenResponse res = notificationService.registerDeviceToken(
                    DeviceTokenRequest.builder()
                            .fcmToken("   " + maxLenToken + "   ")
                            .deviceType("android")
                            .build()
            );

            assertThat(res.getFcmToken()).isEqualTo(maxLenToken);
            verify(deviceTokenRepository).deleteByFcmTokenAndAccountIdNot(maxLenToken, 50L);

            assertThatThrownBy(() -> notificationService.registerDeviceToken(
                    DeviceTokenRequest.builder()
                            .fcmToken("a".repeat(513))
                            .deviceType("android")
                            .build()
            ))
                    .isInstanceOf(AppException.class)
                    .extracting(ex -> ((AppException) ex).getErrorCode())
                    .isEqualTo(ErrorCode.INVALID_PARAMETER_VALUE);
        }

        @Test
        @DisplayName("Maps deleted-account FK violation (fk_device_tokens_taikhoan) to USER_ACCOUNT_NOT_FOUND (3007)")
        void registerDeviceToken_deletedAccountFkViolation_throws3007() {
            authenticateAs(999L, 9L, "benh_nhan");
            when(deviceTokenRepository.findByAccountIdAndFcmToken(999L, "tok_fk"))
                    .thenReturn(Optional.empty())
                    .thenReturn(Optional.empty());
            when(deviceTokenRepository.saveAndFlush(any(DeviceToken.class)))
                    .thenThrow(new DataIntegrityViolationException("violates foreign key constraint \"fk_device_tokens_taikhoan\""));

            assertThatThrownBy(() -> notificationService.registerDeviceToken(
                    DeviceTokenRequest.builder().fcmToken("tok_fk").deviceType("ios").build()
            ))
                    .isInstanceOf(AppException.class)
                    .extracting(ex -> ((AppException) ex).getErrorCode())
                    .isEqualTo(ErrorCode.USER_ACCOUNT_NOT_FOUND);
        }

        @Test
        @DisplayName("Updates existing DeviceToken idempotently when (accountId, fcmToken) already exists")
        void registerDeviceToken_existingToken_updatesDeviceTypeAndTimestamp() {
            authenticateAs(50L, 9L, "benh_nhan");
            OffsetDateTime initialTime = OffsetDateTime.parse("2026-11-01T00:00:00Z");
            DeviceToken existing = DeviceToken.builder()
                    .deviceTokenId(7L)
                    .accountId(50L)
                    .fcmToken("tok_existing")
                    .deviceType("android")
                    .createdAt(initialTime)
                    .updatedAt(initialTime)
                    .build();

            when(deviceTokenRepository.findByAccountIdAndFcmToken(50L, "tok_existing"))
                    .thenReturn(Optional.of(existing));
            when(deviceTokenRepository.saveAndFlush(any(DeviceToken.class)))
                    .thenAnswer(inv -> inv.getArgument(0));

            DeviceTokenResponse res = notificationService.registerDeviceToken(
                    DeviceTokenRequest.builder()
                            .fcmToken("tok_existing")
                            .deviceType("ios")
                            .build()
            );

            assertThat(res.getFcmToken()).isEqualTo("tok_existing");
            assertThat(res.getDeviceType()).isEqualTo("ios");
            assertThat(existing.getDeviceType()).isEqualTo("ios");
            assertThat(existing.getUpdatedAt()).isAfter(initialTime);
        }

        @Test
        @DisplayName("Handles concurrent uq_device_tokens_account_token race condition gracefully by updating winner row")
        void registerDeviceToken_concurrentUniqueViolation_recoversIdempotently() {
            authenticateAs(50L, 9L, "benh_nhan");
            DeviceToken winner = DeviceToken.builder()
                    .deviceTokenId(8L)
                    .accountId(50L)
                    .fcmToken("tok_race")
                    .deviceType("android")
                    .createdAt(OffsetDateTime.parse("2026-12-01T01:00:00Z"))
                    .updatedAt(OffsetDateTime.parse("2026-12-01T01:00:00Z"))
                    .build();

            when(deviceTokenRepository.findByAccountIdAndFcmToken(50L, "tok_race"))
                    .thenReturn(Optional.empty())
                    .thenReturn(Optional.of(winner));
            when(deviceTokenRepository.saveAndFlush(any(DeviceToken.class)))
                    .thenThrow(new DataIntegrityViolationException("uq_device_tokens_account_token"))
                    .thenAnswer(inv -> inv.getArgument(0));

            DeviceTokenResponse res = notificationService.registerDeviceToken(
                    DeviceTokenRequest.builder()
                            .fcmToken("tok_race")
                            .deviceType("ios")
                            .build()
            );

            assertThat(res.getFcmToken()).isEqualTo("tok_race");
            assertThat(res.getDeviceType()).isEqualTo("ios");
            verify(deviceTokenRepository, times(2)).saveAndFlush(any(DeviceToken.class));
        }

        @Test
        @DisplayName("Rejects invalid device_type with 2003 and blank parameters with 2001")
        void registerDeviceToken_invalidInput_throwsExpectedErrorCode() {
            authenticateAs(50L, 9L, "benh_nhan");

            assertThatThrownBy(() -> notificationService.registerDeviceToken(
                    DeviceTokenRequest.builder().fcmToken("tok").deviceType("windows").build()
            ))
                    .isInstanceOf(AppException.class)
                    .extracting(ex -> ((AppException) ex).getErrorCode())
                    .isEqualTo(ErrorCode.INVALID_PARAMETER_VALUE);

            assertThatThrownBy(() -> notificationService.registerDeviceToken(
                    DeviceTokenRequest.builder().fcmToken("  ").deviceType("android").build()
            ))
                    .isInstanceOf(AppException.class)
                    .extracting(ex -> ((AppException) ex).getErrorCode())
                    .isEqualTo(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }

        @Test
        @DisplayName("unregisterDeviceToken deletes trimmed token scoped to current account")
        void unregisterDeviceToken_validToken_deletesScopedToAccount() {
            authenticateAs(50L, 9L, "benh_nhan");

            notificationService.unregisterDeviceToken("  tok_unregister_1  ");

            verify(deviceTokenRepository).deleteByAccountIdAndFcmToken(50L, "tok_unregister_1");
        }

        @Test
        @DisplayName("unregisterDeviceToken executes cleanly inside TransactionTemplate when TransactionManager is active")
        void unregisterDeviceToken_withTransactionManager_doesNotThrowNpe() {
            authenticateAs(50L, 9L, "benh_nhan");
            PlatformTransactionManager txManager = org.mockito.Mockito.mock(PlatformTransactionManager.class);
            SimpleTransactionStatus txStatus = new SimpleTransactionStatus();
            when(txManager.getTransaction(any(TransactionDefinition.class))).thenReturn(txStatus);
            NotificationServiceImpl serviceWithTx = new NotificationServiceImpl(
                    deviceTokenRepository,
                    notificationRepository,
                    pushNotificationSender,
                    userNotificationSettingRepository,
                    userAccountRepository,
                    txManager);

            assertThatCode(() -> serviceWithTx.unregisterDeviceToken("tok_tx")).doesNotThrowAnyException();

            verify(deviceTokenRepository).deleteByAccountIdAndFcmToken(50L, "tok_tx");
            verify(txManager).commit(txStatus);
        }

        @Test
        @DisplayName("unregisterDeviceToken rejects blank or overlong tokens without touching repository")
        void unregisterDeviceToken_invalidToken_throwsValidationError() {
            authenticateAs(50L, 9L, "benh_nhan");

            assertThatThrownBy(() -> notificationService.unregisterDeviceToken("   "))
                    .isInstanceOf(AppException.class)
                    .extracting(ex -> ((AppException) ex).getErrorCode())
                    .isEqualTo(ErrorCode.MISSING_REQUIRED_PARAMETER);

            assertThatThrownBy(() -> notificationService.unregisterDeviceToken("x".repeat(600)))
                    .isInstanceOf(AppException.class)
                    .extracting(ex -> ((AppException) ex).getErrorCode())
                    .isEqualTo(ErrorCode.INVALID_PARAMETER_VALUE);

            verify(deviceTokenRepository, never()).deleteByAccountIdAndFcmToken(any(), any());
        }
    }

    @Nested
    @DisplayName("SLICE_2_NOTIFICATION_INBOX")
    class NotificationInboxTests {

        @Test
        @DisplayName("getNotifications queries current accountId (userId) with 1-based page converted to 0-based Pageable")
        void getNotifications_queriesByCurrentUserIdAndMapsPage() {
            authenticateAs(50L, 9L, "benh_nhan");
            OffsetDateTime createdAt = OffsetDateTime.parse("2026-12-01T07:00:00Z");
            Notification entity = Notification.builder()
                    .notificationId(105L)
                    .accountId(50L)
                    .title("Đã có kết quả xét nghiệm mới")
                    .body("Xét nghiệm IgE đã có kết quả: 120 IU/mL")
                    .notificationType("lab_result")
                    .referenceId("patient_lab:101")
                    .isRead(false)
                    .createdAt(createdAt)
                    .updatedAt(createdAt)
                    .build();

            when(notificationRepository.findByAccountIdOrderByCreatedAtDescNotificationIdDesc(
                    org.mockito.ArgumentMatchers.eq(50L), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of(entity), PageRequest.of(1, 10), 11L));

            NotificationPageResponse page = notificationService.getNotifications(2, 10);

            ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
            verify(notificationRepository).findByAccountIdOrderByCreatedAtDescNotificationIdDesc(
                    org.mockito.ArgumentMatchers.eq(50L), pageableCaptor.capture());
            assertThat(pageableCaptor.getValue().getPageNumber()).isEqualTo(1);
            assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(10);

            assertThat(page.getPage()).isEqualTo(2);
            assertThat(page.getLimit()).isEqualTo(10);
            assertThat(page.getTotalRecords()).isEqualTo(11L);
            assertThat(page.getTotalPages()).isEqualTo(2);
            assertThat(page.getItems()).hasSize(1);
            assertThat(page.getItems().get(0).getId()).isEqualTo("105");
            assertThat(page.getItems().get(0).getType()).isEqualTo("lab_result");
            assertThat(page.getItems().get(0).getReferenceId()).isEqualTo("patient_lab:101");
            assertThat(page.getItems().get(0).getIsRead()).isFalse();
            assertThat(page.getItems().get(0).getCreatedAt()).isEqualTo(createdAt);
        }

        @Test
        @DisplayName("getNotifications rejects invalid page or limit with 2003")
        void getNotifications_invalidPageOrLimit_throws2003() {
            authenticateAs(50L, 9L, "benh_nhan");

            assertThatThrownBy(() -> notificationService.getNotifications(0, 20))
                    .isInstanceOf(AppException.class)
                    .extracting(ex -> ((AppException) ex).getErrorCode())
                    .isEqualTo(ErrorCode.INVALID_PARAMETER_VALUE);

            assertThatThrownBy(() -> notificationService.getNotifications(1, 101))
                    .isInstanceOf(AppException.class)
                    .extracting(ex -> ((AppException) ex).getErrorCode())
                    .isEqualTo(ErrorCode.INVALID_PARAMETER_VALUE);
        }

        @Test
        @DisplayName("markAsRead marks owner notification read=true, throws 9994 if missing/non-numeric, and 1009 if different owner")
        void markAsRead_ownerAndErrorPaths() {
            authenticateAs(50L, 9L, "benh_nhan");
            OffsetDateTime createdAt = OffsetDateTime.parse("2026-12-01T06:00:00Z");
            Notification owned = Notification.builder()
                    .notificationId(105L)
                    .accountId(50L)
                    .title("Thông báo")
                    .body("Nội dung")
                    .notificationType("general")
                    .isRead(false)
                    .createdAt(createdAt)
                    .updatedAt(createdAt)
                    .build();

            when(notificationRepository.findById(105L)).thenReturn(Optional.of(owned));
            when(notificationRepository.saveAndFlush(any(Notification.class)))
                    .thenAnswer(inv -> inv.getArgument(0));

            NotificationItemResponse updated = notificationService.markAsRead("105");
            assertThat(updated.getIsRead()).isTrue();
            assertThat(owned.getIsRead()).isTrue();

            Notification otherAccountNotif = Notification.builder()
                    .notificationId(106L)
                    .accountId(30L)
                    .title("Thông báo bác sĩ")
                    .body("Nội dung")
                    .notificationType("general")
                    .isRead(false)
                    .createdAt(createdAt)
                    .updatedAt(createdAt)
                    .build();
            when(notificationRepository.findById(106L)).thenReturn(Optional.of(otherAccountNotif));

            assertThatThrownBy(() -> notificationService.markAsRead("106"))
                    .isInstanceOf(AppException.class)
                    .extracting(ex -> ((AppException) ex).getErrorCode())
                    .isEqualTo(ErrorCode.SLIDE_FORBIDDEN);

            when(notificationRepository.findById(999L)).thenReturn(Optional.empty());
            assertThatThrownBy(() -> notificationService.markAsRead("999"))
                    .isInstanceOf(AppException.class)
                    .extracting(ex -> ((AppException) ex).getErrorCode())
                    .isEqualTo(ErrorCode.SLIDE_NOT_FOUND);

            assertThatThrownBy(() -> notificationService.markAsRead("notif-invalid"))
                    .isInstanceOf(AppException.class)
                    .extracting(ex -> ((AppException) ex).getErrorCode())
                    .isEqualTo(ErrorCode.SLIDE_NOT_FOUND);
        }

        @Test
        @DisplayName("deleteNotification deletes owner notification, throws 9994 if missing, and 1009 if different owner")
        void deleteNotification_ownerAndErrorPaths() {
            authenticateAs(50L, 9L, "benh_nhan");
            Notification owned = Notification.builder()
                    .notificationId(105L)
                    .accountId(50L)
                    .title("Thông báo")
                    .body("Nội dung")
                    .notificationType("general")
                    .isRead(false)
                    .build();
            when(notificationRepository.findById(105L)).thenReturn(Optional.of(owned));

            notificationService.deleteNotification("105");
            verify(notificationRepository).delete(owned);

            Notification otherAccountNotif = Notification.builder()
                    .notificationId(106L)
                    .accountId(30L)
                    .title("Thông báo")
                    .body("Nội dung")
                    .notificationType("general")
                    .build();
            when(notificationRepository.findById(106L)).thenReturn(Optional.of(otherAccountNotif));

            assertThatThrownBy(() -> notificationService.deleteNotification("106"))
                    .isInstanceOf(AppException.class)
                    .extracting(ex -> ((AppException) ex).getErrorCode())
                    .isEqualTo(ErrorCode.SLIDE_FORBIDDEN);

            when(notificationRepository.findById(999L)).thenReturn(Optional.empty());
            assertThatThrownBy(() -> notificationService.deleteNotification("999"))
                    .isInstanceOf(AppException.class)
                    .extracting(ex -> ((AppException) ex).getErrorCode())
                    .isEqualTo(ErrorCode.SLIDE_NOT_FOUND);
        }
    }

    @Nested
    @DisplayName("SLICE_3_CREATE_AND_DISPATCH_NOTIFICATION")
    class CreateAndDispatchNotificationTests {

        @Test
        @DisplayName("Persists Notification and dispatches registered device tokens to PushNotificationSender")
        void createAndDispatch_withDeviceTokens_savesAndDispatchesPush() {
            List<DeviceToken> tokens = List.of(
                    DeviceToken.builder().deviceTokenId(1L).accountId(50L).fcmToken("tok_a").deviceType("android").build(),
                    DeviceToken.builder().deviceTokenId(2L).accountId(50L).fcmToken("tok_b").deviceType("ios").build()
            );
            when(notificationRepository.saveAndFlush(any(Notification.class))).thenAnswer(inv -> {
                Notification n = inv.getArgument(0);
                n.setNotificationId(200L);
                return n;
            });
            when(deviceTokenRepository.findByAccountId(50L)).thenReturn(tokens);

            NotificationItemResponse created = notificationService.createAndDispatchNotification(
                    50L,
                    "Đã có kết quả xét nghiệm mới",
                    "Xét nghiệm CRP đã có kết quả: 4.5 mg/L",
                    "lab_result",
                    "patient_lab:101"
            );

            assertThat(created.getId()).isEqualTo("200");
            assertThat(created.getType()).isEqualTo("lab_result");
            assertThat(created.getReferenceId()).isEqualTo("patient_lab:101");
            assertThat(created.getIsRead()).isFalse();

            ArgumentCaptor<Notification> notifCaptor = ArgumentCaptor.forClass(Notification.class);
            verify(pushNotificationSender).sendPush(eq(50L), eq(tokens), notifCaptor.capture(), eq(true));
            assertThat(notifCaptor.getValue().getNotificationId()).isEqualTo(200L);
            assertThat(notifCaptor.getValue().getReferenceId()).isEqualTo("patient_lab:101");
        }

        @Test
        @DisplayName("Swallows push sender runtime exceptions so saving lab result / inbox notification never rolls back")
        void createAndDispatch_pushThrowsException_swallowsExceptionAndReturnsSavedNotification() {
            List<DeviceToken> tokens = List.of(
                    DeviceToken.builder().deviceTokenId(1L).accountId(50L).fcmToken("tok_a").deviceType("android").build()
            );
            when(notificationRepository.saveAndFlush(any(Notification.class))).thenAnswer(inv -> {
                Notification n = inv.getArgument(0);
                n.setNotificationId(201L);
                return n;
            });
            when(deviceTokenRepository.findByAccountId(50L)).thenReturn(tokens);
            doThrow(new RuntimeException("FCM gateway timeout"))
                    .when(pushNotificationSender).sendPush(eq(50L), eq(tokens), any(Notification.class), anyBoolean());

            assertThatCode(() -> {
                NotificationItemResponse res = notificationService.createAndDispatchNotification(
                        50L,
                        "Đã có kết quả xét nghiệm mới",
                        "Xét nghiệm TSH đã có kết quả: 2.1 mIU/L",
                        "lab_result",
                        "patient_lab:101"
                );
                assertThat(res.getId()).isEqualTo("201");
            }).doesNotThrowAnyException();

            // Also verify LoggingPushNotificationSender executes safely in both fcmEnabled=false and fcmEnabled=true modes
            LoggingPushNotificationSender disabledSender = new LoggingPushNotificationSender(false);
            LoggingPushNotificationSender misconfiguredEnabledSender = new LoggingPushNotificationSender(true);
            Notification sample = Notification.builder()
                    .notificationId(201L)
                    .notificationType("lab_result")
                    .referenceId("patient_lab:101")
                    .build();
            assertThatCode(() -> disabledSender.sendPush(50L, tokens, sample)).doesNotThrowAnyException();
            assertThatCode(() -> misconfiguredEnabledSender.sendPush(50L, List.of(), sample, false)).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("Still invokes PushNotificationSender with empty token list when account has 0 registered device tokens")
        void createAndDispatch_noDeviceTokens_stillCallsPushSenderWithEmptyList() {
            when(notificationRepository.saveAndFlush(any(Notification.class))).thenAnswer(inv -> {
                Notification n = inv.getArgument(0);
                n.setNotificationId(202L);
                return n;
            });
            when(deviceTokenRepository.findByAccountId(50L)).thenReturn(List.of());

            NotificationItemResponse created = notificationService.createAndDispatchNotification(
                    50L,
                    "Thông báo lịch khám",
                    "Bác sĩ đã tiếp nhận hồ sơ",
                    "appointment",
                    "101"
            );

            assertThat(created.getId()).isEqualTo("202");
            verify(pushNotificationSender).sendPush(eq(50L), eq(List.of()), any(Notification.class), eq(true));
        }
    }

    @Nested
    @DisplayName("SLICE_4_CREATE_NOTIFICATION_AND_SETTINGS_POLICY")
    class CreateNotificationAndSettingsPolicyTests {

        @Test
        @DisplayName("createNotification resolves account_id, user_id, and person_id and returns 9994 if recipient missing")
        void createNotification_resolvesTargetsAndHandlesMissing() {
            UserAccount patientAccount = UserAccount.builder().accountId(50L).username("0912345678").build();
            when(userAccountRepository.findById(50L)).thenReturn(Optional.of(patientAccount));
            when(userAccountRepository.findByPerson_PersonId(9L)).thenReturn(Optional.of(patientAccount));
            when(notificationRepository.saveAndFlush(any(Notification.class))).thenAnswer(inv -> {
                Notification n = inv.getArgument(0);
                n.setNotificationId(300L);
                return n;
            });
            when(deviceTokenRepository.findByAccountId(50L)).thenReturn(List.of());

            NotificationItemResponse byAccount = notificationService.createNotification(
                    CreateNotificationRequest.builder()
                            .accountId(50L)
                            .title("Lịch hẹn")
                            .body("Nhắc lịch hẹn")
                            .type("appointment")
                            .referenceId("101")
                            .build()
            );
            assertThat(byAccount.getId()).isEqualTo("300");

            NotificationItemResponse byUser = notificationService.createNotification(
                    CreateNotificationRequest.builder()
                            .userId(50L)
                            .title("Thông báo")
                            .body("Nội dung")
                            .type("general")
                            .build()
            );
            assertThat(byUser.getId()).isEqualTo("300");

            NotificationItemResponse byPerson = notificationService.createNotification(
                    CreateNotificationRequest.builder()
                            .personId(9L)
                            .title("Kết quả")
                            .body("Có kết quả")
                            .type("lab_result")
                            .referenceId("patient_lab:101")
                            .build()
            );
            assertThat(byPerson.getId()).isEqualTo("300");

            when(userAccountRepository.findById(9999L)).thenReturn(Optional.empty());
            assertThatThrownBy(() -> notificationService.createNotification(
                    CreateNotificationRequest.builder().accountId(9999L).title("T").body("B").type("general").build()
            ))
                    .isInstanceOf(AppException.class)
                    .extracting(ex -> ((AppException) ex).getErrorCode())
                    .isEqualTo(ErrorCode.SLIDE_NOT_FOUND);

            when(userAccountRepository.findByPerson_PersonId(8888L)).thenReturn(Optional.empty());
            assertThatThrownBy(() -> notificationService.createNotification(
                    CreateNotificationRequest.builder().personId(8888L).title("T").body("B").type("general").build()
            ))
                    .isInstanceOf(AppException.class)
                    .extracting(ex -> ((AppException) ex).getErrorCode())
                    .isEqualTo(ErrorCode.SLIDE_NOT_FOUND);
        }

        @Test
        @DisplayName("createAndPushNotification respects lab_result, appointment, uas7, and sound_enabled settings")
        void createAndPushNotification_respectsUserSettings() {
            when(notificationRepository.saveAndFlush(any(Notification.class))).thenAnswer(inv -> {
                Notification n = inv.getArgument(0);
                n.setNotificationId(401L);
                return n;
            });

            // 1. lab_result disabled: saves inbox, skips push
            when(userNotificationSettingRepository.findByAccountId(50L)).thenReturn(Optional.of(
                    UserNotificationSetting.builder()
                            .accountId(50L)
                            .appointmentReminderEnabled(true)
                            .labResultEnabled(false)
                            .uas7ReminderEnabled(true)
                            .soundEnabled(true)
                            .build()
            ));
            NotificationItemResponse labSaved = notificationService.createAndPushNotification(
                    50L, "Kết quả XN", "IgE", "lab_result", "patient_lab:10"
            );
            assertThat(labSaved).isNotNull();
            verify(notificationRepository, times(1)).saveAndFlush(any(Notification.class));
            verify(pushNotificationSender, never()).sendPush(any(), any(), any(), anyBoolean());

            // 2. appointment disabled: saves inbox, skips push
            when(userNotificationSettingRepository.findByAccountId(50L)).thenReturn(Optional.of(
                    UserNotificationSetting.builder()
                            .accountId(50L)
                            .appointmentReminderEnabled(false)
                            .labResultEnabled(true)
                            .uas7ReminderEnabled(true)
                            .soundEnabled(true)
                            .build()
            ));
            NotificationItemResponse apptSaved = notificationService.createAndPushNotification(
                    50L, "Lịch khám", "Mai 8h", "appointment", "10"
            );
            assertThat(apptSaved).isNotNull();
            verify(notificationRepository, times(2)).saveAndFlush(any(Notification.class));
            verify(pushNotificationSender, never()).sendPush(any(), any(), any(), anyBoolean());

            // 3. uas7 disabled: skips both DB save and push
            when(userNotificationSettingRepository.findByAccountId(50L)).thenReturn(Optional.of(
                    UserNotificationSetting.builder()
                            .accountId(50L)
                            .appointmentReminderEnabled(true)
                            .labResultEnabled(true)
                            .uas7ReminderEnabled(false)
                            .soundEnabled(true)
                            .build()
            ));
            NotificationItemResponse uas7Skipped = notificationService.createAndPushNotification(
                    50L, "Nhắc UAS7", "Chấm điểm hôm nay", "general", "uas7:2026-12-10"
            );
            assertThat(uas7Skipped).isNull();
            verify(notificationRepository, times(2)).saveAndFlush(any(Notification.class));
            verify(pushNotificationSender, never()).sendPush(any(), any(), any(), anyBoolean());

            // 4. sound_enabled = false: forwards soundEnabled=false to PushNotificationSender
            when(userNotificationSettingRepository.findByAccountId(50L)).thenReturn(Optional.of(
                    UserNotificationSetting.builder()
                            .accountId(50L)
                            .appointmentReminderEnabled(true)
                            .labResultEnabled(true)
                            .uas7ReminderEnabled(true)
                            .soundEnabled(false)
                            .build()
            ));
            when(deviceTokenRepository.findByAccountId(50L)).thenReturn(List.of());
            NotificationItemResponse silentPush = notificationService.createAndPushNotification(
                    50L, "Đơn thuốc mới", "Xem đơn thuốc", "general", "rx:101"
            );
            assertThat(silentPush).isNotNull();
            verify(pushNotificationSender).sendPush(eq(50L), eq(List.of()), any(Notification.class), eq(false));
        }
    }

    @Nested
    @DisplayName("SLICE_5_NOTIFICATION_SETTINGS")
    class NotificationSettingsTests {

        @Test
        @DisplayName("getNotificationSettings returns all-true defaults when absent and persisted values when present")
        void getNotificationSettings_defaultAndPersisted() {
            authenticateAs(50L, 9L, "benh_nhan");
            when(userNotificationSettingRepository.findByAccountId(50L)).thenReturn(Optional.empty());

            NotificationSettingsResponse defaults = notificationService.getNotificationSettings();
            assertThat(defaults.getAppointmentReminderEnabled()).isTrue();
            assertThat(defaults.getLabResultEnabled()).isTrue();
            assertThat(defaults.getUas7ReminderEnabled()).isTrue();
            assertThat(defaults.getSoundEnabled()).isTrue();

            when(userNotificationSettingRepository.findByAccountId(50L)).thenReturn(Optional.of(
                    UserNotificationSetting.builder()
                            .accountId(50L)
                            .appointmentReminderEnabled(false)
                            .labResultEnabled(true)
                            .uas7ReminderEnabled(false)
                            .soundEnabled(false)
                            .build()
            ));

            NotificationSettingsResponse saved = notificationService.getNotificationSettings();
            assertThat(saved.getAppointmentReminderEnabled()).isFalse();
            assertThat(saved.getLabResultEnabled()).isTrue();
            assertThat(saved.getUas7ReminderEnabled()).isFalse();
            assertThat(saved.getSoundEnabled()).isFalse();
        }

        @Test
        @DisplayName("updateNotificationSettings upserts idempotently and recovers from concurrent insert conflict")
        void updateNotificationSettings_upsertAndRaceRecovery() {
            authenticateAs(50L, 9L, "benh_nhan");
            when(userNotificationSettingRepository.findByAccountId(50L)).thenReturn(Optional.empty());
            when(userNotificationSettingRepository.saveAndFlush(any(UserNotificationSetting.class)))
                    .thenAnswer(inv -> inv.getArgument(0));

            NotificationSettingsResponse created = notificationService.updateNotificationSettings(
                    NotificationSettingsRequest.builder()
                            .labResultEnabled(false)
                            .soundEnabled(false)
                            .build()
            );
            assertThat(created.getAppointmentReminderEnabled()).isTrue();
            assertThat(created.getLabResultEnabled()).isFalse();
            assertThat(created.getUas7ReminderEnabled()).isTrue();
            assertThat(created.getSoundEnabled()).isFalse();

            UserNotificationSetting winner = UserNotificationSetting.builder()
                    .accountId(50L)
                    .appointmentReminderEnabled(true)
                    .labResultEnabled(true)
                    .uas7ReminderEnabled(true)
                    .soundEnabled(true)
                    .build();
            when(userNotificationSettingRepository.findByAccountId(50L))
                    .thenReturn(Optional.empty())
                    .thenReturn(Optional.of(winner));
            when(userNotificationSettingRepository.saveAndFlush(any(UserNotificationSetting.class)))
                    .thenThrow(new DataIntegrityViolationException("duplicate key value violates unique constraint"))
                    .thenAnswer(inv -> inv.getArgument(0));

            NotificationSettingsResponse recovered = notificationService.updateNotificationSettings(
                    NotificationSettingsRequest.builder().uas7ReminderEnabled(false).build()
            );
            assertThat(recovered.getUas7ReminderEnabled()).isFalse();
            assertThat(recovered.getSoundEnabled()).isTrue();
        }
    }
}
