package com.example.drmayday.features.notification.scheduler;

import com.example.drmayday.entity.MedicalRecord;
import com.example.drmayday.entity.Notification;
import com.example.drmayday.entity.UserAccount;
import com.example.drmayday.features.notification.service.NotificationService;
import com.example.drmayday.repository.DailyUasLogRepository;
import com.example.drmayday.repository.MedicalRecordRepository;
import com.example.drmayday.repository.NotificationRepository;
import com.example.drmayday.repository.UserAccountRepository;
import com.example.drmayday.repository.UserNotificationSettingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Locale;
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
    private static final String DEFAULT_TITLE = "Nhắc chấm điểm UAS7 hôm nay";
    private static final String DEFAULT_BODY =
            "Bạn chưa ghi nhận điểm UAS7 hôm nay. Hãy dành 1 phút cập nhật nhật ký triệu chứng để bác sĩ theo dõi chính xác.";
    private static final int PAGE_SIZE = 200;

    private final MedicalRecordRepository medicalRecordRepository;
    private final DailyUasLogRepository dailyUasLogRepository;
    private final UserAccountRepository userAccountRepository;
    private final UserNotificationSettingRepository userNotificationSettingRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationService notificationService;
    private final Clock clock;

    @Autowired
    public Uas7ReminderScheduler(MedicalRecordRepository medicalRecordRepository,
                                 DailyUasLogRepository dailyUasLogRepository,
                                 UserAccountRepository userAccountRepository,
                                 UserNotificationSettingRepository userNotificationSettingRepository,
                                 NotificationRepository notificationRepository,
                                 NotificationService notificationService) {
        this(medicalRecordRepository, dailyUasLogRepository, userAccountRepository,
                userNotificationSettingRepository, notificationRepository, notificationService,
                Clock.system(CLINIC_ZONE));
    }

    public Uas7ReminderScheduler(MedicalRecordRepository medicalRecordRepository,
                                 DailyUasLogRepository dailyUasLogRepository,
                                 UserAccountRepository userAccountRepository,
                                 UserNotificationSettingRepository userNotificationSettingRepository,
                                 NotificationRepository notificationRepository,
                                 NotificationService notificationService,
                                 Clock clock) {
        this.medicalRecordRepository = medicalRecordRepository;
        this.dailyUasLogRepository = dailyUasLogRepository;
        this.userAccountRepository = userAccountRepository;
        this.userNotificationSettingRepository = userNotificationSettingRepository;
        this.notificationRepository = notificationRepository;
        this.notificationService = notificationService;
        this.clock = Objects.requireNonNullElse(clock, Clock.system(CLINIC_ZONE));
    }

    @Scheduled(cron = "${app.uas7-reminder.cron:0 0 20 * * *}", zone = "Asia/Ho_Chi_Minh")
    public void sendDailyUas7Reminders() {
        LocalDate scoreDate = LocalDate.now(clock.withZone(CLINIC_ZONE));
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
        Set<Long> patientIds = new LinkedHashSet<>();
        int pageIndex = 0;
        Page<MedicalRecord> page;
        do {
            page = medicalRecordRepository.findFiltered(
                    null,
                    RECORD_TYPE_CHRONIC,
                    null,
                    PageRequest.of(pageIndex, PAGE_SIZE)
            );
            if (page == null || page.isEmpty()) {
                break;
            }
            for (MedicalRecord record : page.getContent()) {
                if (isEligibleActiveChronicRecord(record)) {
                    patientIds.add(record.getPatientId());
                }
            }
            pageIndex++;
        } while (page.hasNext());
        return patientIds;
    }

    private static boolean isEligibleActiveChronicRecord(MedicalRecord record) {
        if (record == null || record.getPatientId() == null) {
            return false;
        }
        String type = trimToNull(record.getMedicalRecordType());
        if (!RECORD_TYPE_CHRONIC.equalsIgnoreCase(type)) {
            return false;
        }
        String status = trimToNull(record.getStatus());
        return status != null && ACTIVE_RECORD_STATUSES.contains(status.toLowerCase(Locale.ROOT));
    }

    private boolean hasExistingReminder(Long accountId, String referenceId) {
        int pageIndex = 0;
        Page<Notification> page;
        do {
            page = notificationRepository.findByAccountIdOrderByCreatedAtDescNotificationIdDesc(
                    accountId,
                    PageRequest.of(pageIndex, PAGE_SIZE)
            );
            if (page == null || page.isEmpty()) {
                return false;
            }
            for (Notification notification : page.getContent()) {
                if (notification != null && referenceId.equals(notification.getReferenceId())) {
                    return true;
                }
            }
            pageIndex++;
        } while (page.hasNext());
        return false;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
