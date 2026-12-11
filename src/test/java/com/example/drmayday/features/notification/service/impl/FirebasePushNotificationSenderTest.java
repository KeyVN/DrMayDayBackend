package com.example.drmayday.features.notification.service.impl;

import com.example.drmayday.entity.DeviceToken;
import com.example.drmayday.entity.Notification;
import com.example.drmayday.features.notification.service.PushNotificationSender;
import com.example.drmayday.repository.DeviceTokenRepository;
import com.google.firebase.FirebaseApp;
import com.google.firebase.messaging.BatchResponse;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.MulticastMessage;
import com.google.firebase.messaging.SendResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FirebasePushNotificationSenderTest {

    @Mock
    private DeviceTokenRepository deviceTokenRepository;

    @Mock
    private FirebaseMessaging firebaseMessaging;

    @Mock
    private PushNotificationSender fallbackSender;

    @AfterEach
    void cleanupFirebaseApp() {
        FirebaseApp.getApps().stream()
                .filter(app -> FirebasePushNotificationSender.FIREBASE_APP_NAME.equals(app.getName()))
                .forEach(FirebaseApp::delete);
    }

    @Test
    @DisplayName("Falls back safely to LoggingPushNotificationSender when credentials JSON is blank or invalid")
    void constructor_blankOrMalformedCredentials_fallsBackToLoggerWithoutCrashing() {
        LoggingPushNotificationSender loggerFallback = new LoggingPushNotificationSender(true);

        FirebasePushNotificationSender blankSender =
                new FirebasePushNotificationSender("   ", deviceTokenRepository, loggerFallback);
        FirebasePushNotificationSender invalidJsonSender =
                new FirebasePushNotificationSender("{not-valid-json}", deviceTokenRepository, loggerFallback);
        FirebasePushNotificationSender invalidBase64Sender =
                new FirebasePushNotificationSender("not_base64!!!", deviceTokenRepository, loggerFallback);

        assertThat(blankSender.isLiveFcmActive()).isFalse();
        assertThat(invalidJsonSender.isLiveFcmActive()).isFalse();
        assertThat(invalidBase64Sender.isLiveFcmActive()).isFalse();

        Notification notif = Notification.builder()
                .notificationId(10L)
                .title("Test")
                .body("Body")
                .notificationType("general")
                .build();
        List<DeviceToken> tokens = List.of(DeviceToken.builder().fcmToken("tok_1").deviceType("android").build());

        assertThatCode(() -> blankSender.sendPush(50L, tokens, notif, true)).doesNotThrowAnyException();
        assertThatCode(() -> invalidJsonSender.sendPush(50L, tokens, notif, false)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Initializes FirebaseApp idempotently from raw JSON and Base64 credentials without duplicate app error")
    void constructor_validRawAndBase64Credentials_initializesIdempotently() throws Exception {
        String rawJson = buildSyntheticServiceAccountJson();
        String base64Json = Base64.getEncoder().encodeToString(rawJson.getBytes(StandardCharsets.UTF_8));
        LoggingPushNotificationSender loggerFallback = new LoggingPushNotificationSender(true);

        FirebasePushNotificationSender rawSender =
                new FirebasePushNotificationSender(rawJson, deviceTokenRepository, loggerFallback);
        FirebasePushNotificationSender base64Sender =
                new FirebasePushNotificationSender(base64Json, deviceTokenRepository, loggerFallback);

        assertThat(rawSender.isLiveFcmActive()).isTrue();
        assertThat(base64Sender.isLiveFcmActive()).isTrue();
        assertThat(FirebaseApp.getApps().stream()
                .filter(app -> FirebasePushNotificationSender.FIREBASE_APP_NAME.equals(app.getName()))
                .count()).isEqualTo(1);
    }

    @Test
    @DisplayName("Sends MulticastMessage with notification + data payload and removes UNREGISTERED/INVALID_ARGUMENT tokens")
    void sendPush_liveFcm_sendsMulticastAndCleansUpDeadTokens() throws Exception {
        FirebasePushNotificationSender sender =
                new FirebasePushNotificationSender(firebaseMessaging, deviceTokenRepository, fallbackSender);

        DeviceToken okToken = DeviceToken.builder().deviceTokenId(1L).accountId(50L).fcmToken("tok_ok").deviceType("android").build();
        DeviceToken unregisteredToken = DeviceToken.builder().deviceTokenId(2L).accountId(50L).fcmToken("tok_gone").deviceType("ios").build();
        DeviceToken invalidToken = DeviceToken.builder().deviceTokenId(3L).accountId(50L).fcmToken("tok_bad").deviceType("android").build();
        DeviceToken transientFailToken = DeviceToken.builder().deviceTokenId(4L).accountId(50L).fcmToken("tok_retry").deviceType("android").build();

        SendResponse okResp = mock(SendResponse.class);
        when(okResp.isSuccessful()).thenReturn(true);

        FirebaseMessagingException unregisteredEx = mock(FirebaseMessagingException.class);
        when(unregisteredEx.getMessagingErrorCode()).thenReturn(MessagingErrorCode.UNREGISTERED);
        SendResponse unregisteredResp = mock(SendResponse.class);
        when(unregisteredResp.isSuccessful()).thenReturn(false);
        when(unregisteredResp.getException()).thenReturn(unregisteredEx);

        FirebaseMessagingException invalidEx = mock(FirebaseMessagingException.class);
        when(invalidEx.getMessagingErrorCode()).thenReturn(MessagingErrorCode.INVALID_ARGUMENT);
        SendResponse invalidResp = mock(SendResponse.class);
        when(invalidResp.isSuccessful()).thenReturn(false);
        when(invalidResp.getException()).thenReturn(invalidEx);

        FirebaseMessagingException unavailableEx = mock(FirebaseMessagingException.class);
        when(unavailableEx.getMessagingErrorCode()).thenReturn(MessagingErrorCode.UNAVAILABLE);
        SendResponse unavailableResp = mock(SendResponse.class);
        when(unavailableResp.isSuccessful()).thenReturn(false);
        when(unavailableResp.getException()).thenReturn(unavailableEx);

        BatchResponse batchResponse = mock(BatchResponse.class);
        when(batchResponse.getResponses()).thenReturn(List.of(okResp, unregisteredResp, invalidResp, unavailableResp));
        when(firebaseMessaging.sendEachForMulticast(any(MulticastMessage.class))).thenReturn(batchResponse);

        Notification notif = Notification.builder()
                .notificationId(105L)
                .accountId(50L)
                .title("Đã có kết quả xét nghiệm mới")
                .body("Xét nghiệm IgE đã có kết quả")
                .notificationType("lab_result")
                .referenceId("patient_lab:101")
                .build();

        sender.sendPush(50L, List.of(okToken, unregisteredToken, invalidToken, transientFailToken), notif, false);

        ArgumentCaptor<MulticastMessage> msgCaptor = ArgumentCaptor.forClass(MulticastMessage.class);
        verify(firebaseMessaging).sendEachForMulticast(msgCaptor.capture());
        assertThat(msgCaptor.getValue()).isNotNull();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<DeviceToken>> deletedCaptor = ArgumentCaptor.forClass(List.class);
        verify(deviceTokenRepository).deleteAllInBatch(deletedCaptor.capture());
        assertThat(deletedCaptor.getValue()).containsExactly(unregisteredToken);
        verifyNoInteractions(fallbackSender);
    }

    @Test
    @DisplayName("Skips FCM network call when device token list is empty and catches FirebaseMessagingException")
    void sendPush_emptyTokensOrFcmError_handledGracefully() throws Exception {
        FirebasePushNotificationSender sender =
                new FirebasePushNotificationSender(firebaseMessaging, deviceTokenRepository, fallbackSender);

        Notification notif = Notification.builder()
                .notificationId(200L)
                .title("Nhắc chấm UAS7")
                .body("Hôm nay bạn chưa chấm UAS7")
                .notificationType("general")
                .referenceId("uas7:2026-12-10")
                .build();

        sender.sendPush(50L, List.of(), notif, true);
        verify(firebaseMessaging, never()).sendEachForMulticast(any());

        DeviceToken tok = DeviceToken.builder().deviceTokenId(1L).accountId(50L).fcmToken("tok_1").deviceType("android").build();
        FirebaseMessagingException fme = mock(FirebaseMessagingException.class);
        when(fme.getMessagingErrorCode()).thenReturn(MessagingErrorCode.INTERNAL);
        when(firebaseMessaging.sendEachForMulticast(any(MulticastMessage.class))).thenThrow(fme);

        assertThatCode(() -> sender.sendPush(50L, List.of(tok), notif, true)).doesNotThrowAnyException();
        verify(deviceTokenRepository, never()).deleteAllInBatch(any());
    }

    private static String buildSyntheticServiceAccountJson() throws Exception {
        KeyPairGenerator keyGen = KeyPairGenerator.getInstance("RSA");
        keyGen.initialize(2048);
        KeyPair keyPair = keyGen.generateKeyPair();
        String base64PrivateKey = Base64.getEncoder().encodeToString(keyPair.getPrivate().getEncoded());
        String pem = "-----BEGIN PRIVATE KEY-----\\n" + base64PrivateKey + "\\n-----END PRIVATE KEY-----\\n";

        return """
                {
                  "type": "service_account",
                  "project_id": "drmayday-test",
                  "private_key_id": "key-id-1",
                  "private_key": "%s",
                  "client_email": "firebase-adminsdk@drmayday-test.iam.gserviceaccount.com",
                  "client_id": "1234567890",
                  "auth_uri": "https://accounts.google.com/o/oauth2/auth",
                  "token_uri": "https://oauth2.googleapis.com/token"
                }
                """.formatted(pem);
    }
}
