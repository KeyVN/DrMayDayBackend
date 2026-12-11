package com.example.drmayday.features.notification.service.impl;

import com.example.drmayday.entity.DeviceToken;
import com.example.drmayday.entity.Notification;
import com.example.drmayday.features.notification.service.PushNotificationSender;
import com.example.drmayday.repository.DeviceTokenRepository;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.AndroidConfig;
import com.google.firebase.messaging.AndroidNotification;
import com.google.firebase.messaging.ApnsConfig;
import com.google.firebase.messaging.Aps;
import com.google.firebase.messaging.BatchResponse;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.MulticastMessage;
import com.google.firebase.messaging.SendResponse;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Live Firebase Cloud Messaging adapter activated when {@code app.fcm.enabled=true}.
 * Safely degrades to {@link LoggingPushNotificationSender} when credentials are absent or invalid.
 */
@Component
@Primary
@ConditionalOnProperty(name = "app.fcm.enabled", havingValue = "true")
public class FirebasePushNotificationSender implements PushNotificationSender {

    private static final Logger log = LoggerFactory.getLogger(FirebasePushNotificationSender.class);
    static final String FIREBASE_APP_NAME = "drmayday-fcm";
    private static final int FCM_MULTICAST_BATCH_LIMIT = 500;

    private final @Nullable FirebaseMessaging firebaseMessaging;
    private final DeviceTokenRepository deviceTokenRepository;
    private final PushNotificationSender fallbackSender;
    private final @Nullable TransactionTemplate requiresNewTx;

    @Autowired
    public FirebasePushNotificationSender(
            @Value("${app.fcm.credentials-json:}") String credentialsJson,
            DeviceTokenRepository deviceTokenRepository,
            LoggingPushNotificationSender fallbackSender,
            @Autowired(required = false) @Nullable PlatformTransactionManager transactionManager) {
        this.deviceTokenRepository = deviceTokenRepository;
        this.fallbackSender = fallbackSender;
        this.firebaseMessaging = initializeFirebaseMessaging(credentialsJson);
        this.requiresNewTx = createRequiresNewTx(transactionManager);
    }

    FirebasePushNotificationSender(
            @Value("${app.fcm.credentials-json:}") String credentialsJson,
            DeviceTokenRepository deviceTokenRepository,
            LoggingPushNotificationSender fallbackSender) {
        this(credentialsJson, deviceTokenRepository, fallbackSender, null);
    }

    FirebasePushNotificationSender(
            @Nullable FirebaseMessaging firebaseMessaging,
            DeviceTokenRepository deviceTokenRepository,
            PushNotificationSender fallbackSender) {
        this.firebaseMessaging = firebaseMessaging;
        this.deviceTokenRepository = deviceTokenRepository;
        this.fallbackSender = fallbackSender;
        this.requiresNewTx = null;
    }

    private static @Nullable TransactionTemplate createRequiresNewTx(@Nullable PlatformTransactionManager transactionManager) {
        if (transactionManager == null) {
            return null;
        }
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        return template;
    }

    boolean isLiveFcmActive() {
        return firebaseMessaging != null;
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
        if (firebaseMessaging == null) {
            fallbackSender.sendPush(accountId, deviceTokens, notification, soundEnabled);
            return;
        }

        List<DeviceToken> validTokens = filterValidTokens(deviceTokens);
        if (validTokens.isEmpty()) {
            log.debug("[FCM] Skipping live push for accountId={} (0 registered valid device tokens)", accountId);
            return;
        }

        Map<String, String> dataPayload = buildDataPayload(notification);
        com.google.firebase.messaging.Notification fcmNotification = buildFcmNotification(notification);
        AndroidConfig androidConfig = buildAndroidConfig(soundEnabled);
        ApnsConfig apnsConfig = buildApnsConfig(soundEnabled);

        List<DeviceToken> staleTokens = new ArrayList<>();
        for (int start = 0; start < validTokens.size(); start += FCM_MULTICAST_BATCH_LIMIT) {
            int end = Math.min(start + FCM_MULTICAST_BATCH_LIMIT, validTokens.size());
            List<DeviceToken> batch = validTokens.subList(start, end);
            sendBatch(accountId, notification, batch, fcmNotification, dataPayload, androidConfig, apnsConfig, staleTokens);
        }

        cleanupStaleTokens(accountId, staleTokens);
    }

    private void sendBatch(Long accountId,
                           Notification notification,
                           List<DeviceToken> batch,
                           com.google.firebase.messaging.Notification fcmNotification,
                           Map<String, String> dataPayload,
                           AndroidConfig androidConfig,
                           ApnsConfig apnsConfig,
                           List<DeviceToken> staleTokens) {
        List<String> tokenStrings = batch.stream()
                .map(DeviceToken::getFcmToken)
                .toList();

        MulticastMessage message = MulticastMessage.builder()
                .addAllTokens(tokenStrings)
                .setNotification(fcmNotification)
                .putAllData(dataPayload)
                .setAndroidConfig(androidConfig)
                .setApnsConfig(apnsConfig)
                .build();

        try {
            BatchResponse batchResponse = firebaseMessaging.sendEachForMulticast(message);
            if (batchResponse == null || batchResponse.getResponses() == null) {
                return;
            }
            List<SendResponse> responses = batchResponse.getResponses();
            for (int i = 0; i < responses.size() && i < batch.size(); i++) {
                SendResponse sendResponse = responses.get(i);
                if (sendResponse != null && !sendResponse.isSuccessful()) {
                    FirebaseMessagingException ex = sendResponse.getException();
                    MessagingErrorCode errorCode = ex != null ? ex.getMessagingErrorCode() : null;
                    if (errorCode == MessagingErrorCode.UNREGISTERED) {
                        staleTokens.add(batch.get(i));
                    } else {
                        log.warn("[FCM] Failed token delivery for accountId={}, notificationId={}, errorCode={}, msg={}",
                                accountId,
                                notification != null ? notification.getNotificationId() : null,
                                errorCode,
                                ex != null ? ex.getMessage() : "unknown");
                    }
                }
            }
        } catch (FirebaseMessagingException ex) {
            log.warn("[FCM] Multicast send failed for accountId={}, notificationId={}, errorCode={}: {}",
                    accountId,
                    notification != null ? notification.getNotificationId() : null,
                    ex.getMessagingErrorCode(),
                    ex.getMessage());
        } catch (Exception ex) {
            log.warn("[FCM] Unexpected multicast error for accountId={}, notificationId={}: {}",
                    accountId,
                    notification != null ? notification.getNotificationId() : null,
                    ex.getMessage());
        }
    }

    private void cleanupStaleTokens(Long accountId, List<DeviceToken> staleTokens) {
        if (staleTokens.isEmpty() || deviceTokenRepository == null) {
            return;
        }
        try {
            if (requiresNewTx != null) {
                requiresNewTx.executeWithoutResult(status -> deviceTokenRepository.deleteAllInBatch(staleTokens));
            } else {
                deviceTokenRepository.deleteAllInBatch(staleTokens);
            }
            log.info("[FCM] Cleaned up {} stale device token(s) for accountId={}", staleTokens.size(), accountId);
        } catch (Exception ex) {
            log.warn("[FCM] Failed to clean up {} stale device token(s) for accountId={}: {}",
                    staleTokens.size(), accountId, ex.getMessage());
        }
    }

    private static List<DeviceToken> filterValidTokens(List<DeviceToken> deviceTokens) {
        if (deviceTokens == null || deviceTokens.isEmpty()) {
            return List.of();
        }
        List<DeviceToken> valid = new ArrayList<>(deviceTokens.size());
        for (DeviceToken token : deviceTokens) {
            if (token != null && token.getFcmToken() != null && !token.getFcmToken().isBlank()) {
                valid.add(token);
            }
        }
        return valid;
    }

    private static Map<String, String> buildDataPayload(Notification notification) {
        Map<String, String> data = new LinkedHashMap<>();
        String type = notification != null && notification.getNotificationType() != null
                ? notification.getNotificationType()
                : "general";
        String referenceId = notification != null && notification.getReferenceId() != null
                ? notification.getReferenceId()
                : "";
        String notificationId = notification != null && notification.getNotificationId() != null
                ? String.valueOf(notification.getNotificationId())
                : "";

        data.put("type", type);
        data.put("reference_id", referenceId);
        data.put("notification_id", notificationId);
        return data;
    }

    private static com.google.firebase.messaging.Notification buildFcmNotification(Notification notification) {
        return com.google.firebase.messaging.Notification.builder()
                .setTitle(notification != null ? notification.getTitle() : "")
                .setBody(notification != null ? notification.getBody() : "")
                .build();
    }

    private static AndroidConfig buildAndroidConfig(boolean soundEnabled) {
        AndroidNotification.Builder notifBuilder = AndroidNotification.builder()
                .setDefaultSound(soundEnabled);
        if (soundEnabled) {
            notifBuilder.setSound("default");
        }
        return AndroidConfig.builder()
                .setPriority(AndroidConfig.Priority.HIGH)
                .setNotification(notifBuilder.build())
                .build();
    }

    private static ApnsConfig buildApnsConfig(boolean soundEnabled) {
        Aps.Builder apsBuilder = Aps.builder();
        if (soundEnabled) {
            apsBuilder.setSound("default");
        }
        return ApnsConfig.builder()
                .setAps(apsBuilder.build())
                .build();
    }

    private static @Nullable FirebaseMessaging initializeFirebaseMessaging(@Nullable String credentialsJson) {
        byte[] jsonBytes = decodeCredentialsBytes(credentialsJson);
        if (jsonBytes == null) {
            log.warn("[FCM-Config] app.fcm.enabled=true but FIREBASE_CREDENTIALS_JSON is empty or malformed; "
                    + "falling back to LoggingPushNotificationSender (no network push will be sent).");
            return null;
        }

        try {
            GoogleCredentials credentials = GoogleCredentials.fromStream(new ByteArrayInputStream(jsonBytes));
            FirebaseOptions options = FirebaseOptions.builder()
                    .setCredentials(credentials)
                    .build();

            FirebaseApp app = getOrInitializeFirebaseApp(options);
            log.info("[FCM-Config] FirebaseApp '{}' initialized successfully for live FCM push delivery.", app.getName());
            return FirebaseMessaging.getInstance(app);
        } catch (Exception ex) {
            log.warn("[FCM-Config] Failed to initialize FirebaseApp from FIREBASE_CREDENTIALS_JSON; "
                    + "falling back to LoggingPushNotificationSender: {}", ex.getMessage());
            return null;
        }
    }

    private static synchronized FirebaseApp getOrInitializeFirebaseApp(FirebaseOptions options) {
        for (FirebaseApp existing : FirebaseApp.getApps()) {
            if (FIREBASE_APP_NAME.equals(existing.getName())) {
                return existing;
            }
        }
        return FirebaseApp.initializeApp(options, FIREBASE_APP_NAME);
    }

    static byte @Nullable [] decodeCredentialsBytes(@Nullable String rawCredentials) {
        if (rawCredentials == null) {
            return null;
        }
        String trimmed = rawCredentials.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.startsWith("{")) {
            return trimmed.getBytes(StandardCharsets.UTF_8);
        }
        try {
            byte[] decoded = Base64.getMimeDecoder().decode(trimmed);
            String decodedText = new String(decoded, StandardCharsets.UTF_8).trim();
            if (decodedText.startsWith("{")) {
                return decodedText.getBytes(StandardCharsets.UTF_8);
            }
            return null;
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
