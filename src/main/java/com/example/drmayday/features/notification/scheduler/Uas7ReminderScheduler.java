package com.example.drmayday.features.notification.scheduler;

import com.example.drmayday.entity.UserAccount;
import com.example.drmayday.features.notification.service.NotificationService;
import com.example.drmayday.repository.DailyUasLogRepository;
import com.example.drmayday.repository.MedicalRecordRepository;
import com.example.drmayday.repository.NotificationRepository;
import com.example.drmayday.repository.UserAccountRepository;
import com.example.drmayday.repository.UserNotificationSettingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Daily scheduler (Asia/Ho_Chi_Minh) that reminds patients with active chronic urticaria records
 * (`MAN`) who have not submitted today's UAS7 score and still have UAS7 reminders enabled.
 */
@Component
@ConditionalOnProperty(name = "app.uas7-reminder.enabled", havingValue = "true", matchIfMissing = true)
public class Uas7ReminderScheduler {

    private static final Logger log = LoggerFactory.getLogger(Uas7ReminderScheduler.class);

    static final ZoneId CLINIC_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final String RECORD_TYPE_CHRONIC = "MAN";
    private static final Set<String> ACTIVE_RECORD_STATUSES = Set.of("draft", "pending", "in_progress");
    private static final String NOTIFICATION_TYPE = "general";
    private static final String UAS7_REFERENCE_PREFIX = "uas7:";
    private static final String REMINDER_LOCK_PREFIX = "lock:uas7-reminder:";
    private static final Duration REMINDER_LOCK_TTL = Duration.ofMinutes(15);
    private static final String DEFAULT_TITLE = "Nhắc chấm điểm UAS7 hôm nay";
    private static final String DEFAULT_BODY =
            "Bạn chưa ghi nhận điểm UAS7 hôm nay. Hãy dành 1 phút cập nhật nhật ký triệu chứng để bác sĩ theo dõi chính xác.";

    private final MedicalRecordRepository medicalRecordRepository;
    private final DailyUasLogRepository dailyUasLogRepository;
    private final UserAccountRepository userAccountRepository;
    private final UserNotificationSettingRepository userNotificationSettingRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationService notificationService;
    private final StringRedisTemplate redisTemplate;
    private final Clock clock;
    private final ZoneId reminderZone;

    @Autowired
    public Uas7ReminderScheduler(MedicalRecordRepository medicalRecordRepository,
                                 DailyUasLogRepository dailyUasLogRepository,
                                 UserAccountRepository userAccountRepository,
                                 UserNotificationSettingRepository userNotificationSettingRepository,
                                 NotificationRepository notificationRepository,
                                 NotificationService notificationService,
                                 ObjectProvider<StringRedisTemplate> redisTemplateProvider,
                                 ObjectProvider<Clock> clockProvider,
                                 @Value("${app.uas7-reminder.zone:Asia/Ho_Chi_Minh}") String reminderZoneId) {
        this(medicalRecordRepository, dailyUasLogRepository, userAccountRepository,
                userNotificationSettingRepository, notificationRepository, notificationService,
                redisTemplateProvider.getIfAvailable(),
                clockProvider.getIfAvailable(() -> Clock.system(CLINIC_ZONE)),
                parseZone(reminderZoneId));
    }

    public Uas7ReminderScheduler(MedicalRecordRepository medicalRecordRepository,
                                 DailyUasLogRepository dailyUasLogRepository,
                                 UserAccountRepository userAccountRepository,
                                 UserNotificationSettingRepository userNotificationSettingRepository,
                                 NotificationRepository notificationRepository,
                                 NotificationService notificationService,
                                 Clock clock) {
        this(medicalRecordRepository, dailyUasLogRepository, userAccountRepository,
                userNotificationSettingRepository, notificationRepository, notificationService,
                null, clock, CLINIC_ZONE);
    }

    public Uas7ReminderScheduler(MedicalRecordRepository medicalRecordRepository,
                                 DailyUasLogRepository dailyUasLogRepository,
                                 UserAccountRepository userAccountRepository,
                                 UserNotificationSettingRepository userNotificationSettingRepository,
                                 NotificationRepository notificationRepository,
                                 NotificationService notificationService,
                                 StringRedisTemplate redisTemplate,
                                 Clock clock,
                                 ZoneId reminderZone) {
        this.medicalRecordRepository = medicalRecordRepository;
        this.dailyUasLogRepository = dailyUasLogRepository;
        this.userAccountRepository = userAccountRepository;
        this.userNotificationSettingRepository = userNotificationSettingRepository;
        this.notificationRepository = notificationRepository;
        this.notificationService = notificationService;
        this.redisTemplate = redisTemplate;
        this.reminderZone = Objects.requireNonNullElse(reminderZone, CLINIC_ZONE);
        this.clock = Objects.requireNonNullElse(clock, Clock.system(this.reminderZone));
    }

    @Scheduled(cron = "${app.uas7-reminder.cron:0 0 20 * * *}", zone = "${app.uas7-reminder.zone:Asia/Ho_Chi_Minh}")
    public void sendDailyUas7Reminders() {
        LocalDate scoreDate = LocalDate.now(clock.withZone(reminderZone));
        if (!acquireDistributedLock(scoreDate)) {
            log.info("Skipping UAS7 reminder run for {}: distributed lock already held", scoreDate);
            return;
        }
        String referenceId = UAS7_REFERENCE_PREFIX + scoreDate;

        Set<Long> activeChronicPatientIds = loadActiveChronicPatientIds();
        if (activeChronicPatientIds.isEmpty()) {
            return;
        }

        Set<Long> remindedAccountIds = new HashSet<>();
        for (Long patientId : activeChronicPatientIds) {
            try {
                processPatientReminder(patientId, scoreDate, referenceId, remindedAccountIds);
            } catch (Exception ex) {
                log.warn("Failed to send UAS7 reminder [patientId={}, scoreDate={}]: {}",
                        patientId, scoreDate, ex.getMessage());
            }
        }
    }

    private boolean acquireDistributedLock(LocalDate scoreDate) {
        if (redisTemplate == null) {
            return true;
        }
        String lockKey = REMINDER_LOCK_PREFIX + scoreDate;
        try {
            Boolean acquired = redisTemplate.opsForValue().setIfAbsent(lockKey, "1", REMINDER_LOCK_TTL);
            return !Boolean.FALSE.equals(acquired);
        } catch (Exception ex) {
            log.warn("Unable to acquire Redis lock for UAS7 reminders [key={}]; proceeding with DB uniqueness fallback: {}",
                    lockKey, ex.getMessage());
            return true;
        }
    }

    private void processPatientReminder(Long patientId,
                                        LocalDate scoreDate,
                                        String referenceId,
                                        Set<Long> remindedAccountIds) {
        if (dailyUasLogRepository.existsByPatientIdAndScoreDate(patientId, scoreDate)) {
            return;
        }

        Optional<UserAccount> accountOpt = userAccountRepository.findByPerson_PersonId(patientId);
        if (accountOpt.isEmpty() || accountOpt.get().getAccountId() == null
                || Boolean.FALSE.equals(accountOpt.get().getActive())) {
            log.debug("Skipping UAS7 reminder: patientId={} has no active UserAccount", patientId);
            return;
        }

        Long accountId = accountOpt.get().getAccountId();
        if (!remindedAccountIds.add(accountId)) {
            return;
        }

        boolean uas7Enabled = userNotificationSettingRepository.findByAccountId(accountId)
                .map(setting -> Boolean.TRUE.equals(setting.getUas7ReminderEnabled()))
                .orElse(true);
        if (!uas7Enabled) {
            return;
        }

        if (hasExistingReminder(accountId, referenceId)) {
            return;
        }

        notificationService.createAndPushNotification(
                accountId,
                DEFAULT_TITLE,
                DEFAULT_BODY,
                NOTIFICATION_TYPE,
                referenceId
        );
    }

    private Set<Long> loadActiveChronicPatientIds() {
        List<Long> ids = medicalRecordRepository.findDistinctPatientIdsByTypeAndStatuses(
                RECORD_TYPE_CHRONIC, ACTIVE_RECORD_STATUSES);
        return ids == null || ids.isEmpty() ? Set.of() : new LinkedHashSet<>(ids);
    }

    private boolean hasExistingReminder(Long accountId, String referenceId) {
        return notificationRepository.existsByAccountIdAndReferenceId(accountId, referenceId);
    }

    private static ZoneId parseZone(String zoneId) {
        if (zoneId == null || zoneId.isBlank()) {
            return CLINIC_ZONE;
        }
        return ZoneId.of(zoneId.trim());
    }
}
