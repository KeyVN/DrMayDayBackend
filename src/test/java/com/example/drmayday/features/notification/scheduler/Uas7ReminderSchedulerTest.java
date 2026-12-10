package com.example.drmayday.features.notification.scheduler;

import com.example.drmayday.entity.MedicalRecord;
import com.example.drmayday.entity.Notification;
import com.example.drmayday.entity.UserAccount;
import com.example.drmayday.entity.UserNotificationSetting;
import com.example.drmayday.features.notification.service.NotificationService;
import com.example.drmayday.repository.DailyUasLogRepository;
import com.example.drmayday.repository.MedicalRecordRepository;
import com.example.drmayday.repository.NotificationRepository;
import com.example.drmayday.repository.UserAccountRepository;
import com.example.drmayday.repository.UserNotificationSettingRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;

import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class Uas7ReminderSchedulerTest {

    @Mock
    private MedicalRecordRepository medicalRecordRepository;

    @Mock
    private DailyUasLogRepository dailyUasLogRepository;

    @Mock
    private UserAccountRepository userAccountRepository;

    @Mock
    private UserNotificationSettingRepository userNotificationSettingRepository;

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private NotificationService notificationService;

    private Uas7ReminderScheduler createScheduler(Instant fixedInstant) {
        return new Uas7ReminderScheduler(
                medicalRecordRepository,
                dailyUasLogRepository,
                userAccountRepository,
                userNotificationSettingRepository,
                notificationRepository,
                notificationService,
                Clock.fixed(fixedInstant, ZoneOffset.UTC)
        );
    }

    @Test
    @DisplayName("[Annotations & Conditional] Uses Asia/Ho_Chi_Minh cron and respects app.uas7-reminder.enabled")
    void annotationsAndConditionalRegistration_matchSpec() throws NoSuchMethodException {
        Method method = Uas7ReminderScheduler.class.getDeclaredMethod("sendDailyUas7Reminders");
        Scheduled scheduled = method.getAnnotation(Scheduled.class);
        assertThat(scheduled).isNotNull();
        assertThat(scheduled.cron()).isEqualTo("${app.uas7-reminder.cron:0 0 20 * * *}");
        assertThat(scheduled.zone()).isEqualTo("Asia/Ho_Chi_Minh");

        ConditionalOnProperty conditional = Uas7ReminderScheduler.class.getAnnotation(ConditionalOnProperty.class);
        assertThat(conditional).isNotNull();
        assertThat(conditional.name()).containsExactly("app.uas7-reminder.enabled");
        assertThat(conditional.havingValue()).isEqualTo("true");
        assertThat(conditional.matchIfMissing()).isTrue();

        ApplicationContextRunner contextRunner = new ApplicationContextRunner()
                .withBean(MedicalRecordRepository.class, () -> medicalRecordRepository)
                .withBean(DailyUasLogRepository.class, () -> dailyUasLogRepository)
                .withBean(UserAccountRepository.class, () -> userAccountRepository)
                .withBean(UserNotificationSettingRepository.class, () -> userNotificationSettingRepository)
                .withBean(NotificationRepository.class, () -> notificationRepository)
                .withBean(NotificationService.class, () -> notificationService)
                .withUserConfiguration(Uas7ReminderScheduler.class);

        contextRunner.run(ctx -> assertThat(ctx).hasSingleBean(Uas7ReminderScheduler.class));
        contextRunner.withPropertyValues("app.uas7-reminder.enabled=false")
                .run(ctx -> assertThat(ctx).doesNotHaveBean(Uas7ReminderScheduler.class));
    }

    @Test
    @DisplayName("[Filtering & Timezone] Reminds active MAN without today log/setting-off/duplicate using Asia/Ho_Chi_Minh date")
    void sendDailyUas7Reminders_filtersActiveManAndRespectsExclusions() {
        // 2026-12-10T18:00:00Z == 2026-12-11T01:00:00+07:00 in Asia/Ho_Chi_Minh
        Uas7ReminderScheduler scheduler = createScheduler(Instant.parse("2026-12-10T18:00:00Z"));
        LocalDate expectedDate = LocalDate.of(2026, 12, 11);
        String expectedRef = "uas7:2026-12-11";

        List<MedicalRecord> records = List.of(
                // Eligible: active MAN (draft), no log, no setting row (defaults true), no existing notif
                MedicalRecord.builder().medicalRecordId(1L).patientId(10L).medicalRecordType("MAN").status("draft").build(),
                // Eligible: active MAN (in_progress), duplicate record for same patient 10 -> remind only once
                MedicalRecord.builder().medicalRecordId(2L).patientId(10L).medicalRecordType("MAN").status("in_progress").build(),
                // Eligible: active MAN (pending), explicit uas7ReminderEnabled=true
                MedicalRecord.builder().medicalRecordId(3L).patientId(11L).medicalRecordType("MAN").status("pending").build(),
                // Excluded: already scored today
                MedicalRecord.builder().medicalRecordId(4L).patientId(12L).medicalRecordType("MAN").status("in_progress").build(),
                // Excluded: uas7ReminderEnabled=false
                MedicalRecord.builder().medicalRecordId(5L).patientId(13L).medicalRecordType("MAN").status("in_progress").build(),
                // Excluded: already reminded today (uas7:2026-12-11 exists)
                MedicalRecord.builder().medicalRecordId(6L).patientId(14L).medicalRecordType("MAN").status("in_progress").build(),
                // Excluded: walk-in patient without UserAccount
                MedicalRecord.builder().medicalRecordId(7L).patientId(15L).medicalRecordType("MAN").status("pending").build(),
                // Excluded: inactive UserAccount
                MedicalRecord.builder().medicalRecordId(8L).patientId(16L).medicalRecordType("MAN").status("pending").build(),
                // Excluded: terminal MAN statuses & acute CAP record
                MedicalRecord.builder().medicalRecordId(9L).patientId(17L).medicalRecordType("MAN").status("completed").build(),
                MedicalRecord.builder().medicalRecordId(10L).patientId(18L).medicalRecordType("MAN").status("cancelled").build(),
                MedicalRecord.builder().medicalRecordId(11L).patientId(19L).medicalRecordType("CAP").status("in_progress").build()
        );

        when(medicalRecordRepository.findFiltered(eq(null), eq("MAN"), eq(null), any(Pageable.class)))
                .thenReturn(new PageImpl<>(records));

        when(dailyUasLogRepository.existsByPatientIdAndScoreDate(10L, expectedDate)).thenReturn(false);
        when(dailyUasLogRepository.existsByPatientIdAndScoreDate(11L, expectedDate)).thenReturn(false);
        when(dailyUasLogRepository.existsByPatientIdAndScoreDate(12L, expectedDate)).thenReturn(true);
        when(dailyUasLogRepository.existsByPatientIdAndScoreDate(13L, expectedDate)).thenReturn(false);
        when(dailyUasLogRepository.existsByPatientIdAndScoreDate(14L, expectedDate)).thenReturn(false);
        when(dailyUasLogRepository.existsByPatientIdAndScoreDate(15L, expectedDate)).thenReturn(false);
        when(dailyUasLogRepository.existsByPatientIdAndScoreDate(16L, expectedDate)).thenReturn(false);

        when(userAccountRepository.findByPerson_PersonId(10L))
                .thenReturn(Optional.of(UserAccount.builder().accountId(100L).active(true).build()));
        when(userAccountRepository.findByPerson_PersonId(11L))
                .thenReturn(Optional.of(UserAccount.builder().accountId(101L).active(true).build()));
        when(userAccountRepository.findByPerson_PersonId(13L))
                .thenReturn(Optional.of(UserAccount.builder().accountId(103L).active(true).build()));
        when(userAccountRepository.findByPerson_PersonId(14L))
                .thenReturn(Optional.of(UserAccount.builder().accountId(104L).active(true).build()));
        when(userAccountRepository.findByPerson_PersonId(15L)).thenReturn(Optional.empty());
        when(userAccountRepository.findByPerson_PersonId(16L))
                .thenReturn(Optional.of(UserAccount.builder().accountId(106L).active(false).build()));

        when(userNotificationSettingRepository.findByAccountId(100L)).thenReturn(Optional.empty());
        when(userNotificationSettingRepository.findByAccountId(101L)).thenReturn(Optional.of(
                UserNotificationSetting.builder().accountId(101L).uas7ReminderEnabled(true).build()));
        when(userNotificationSettingRepository.findByAccountId(103L)).thenReturn(Optional.of(
                UserNotificationSetting.builder().accountId(103L).uas7ReminderEnabled(false).build()));
        when(userNotificationSettingRepository.findByAccountId(104L)).thenReturn(Optional.of(
                UserNotificationSetting.builder().accountId(104L).uas7ReminderEnabled(true).build()));

        when(notificationRepository.findByAccountIdOrderByCreatedAtDescNotificationIdDesc(eq(100L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(
                        Notification.builder().notificationId(1L).accountId(100L).referenceId("uas7:2026-12-10").build()
                )));
        when(notificationRepository.findByAccountIdOrderByCreatedAtDescNotificationIdDesc(eq(101L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));
        when(notificationRepository.findByAccountIdOrderByCreatedAtDescNotificationIdDesc(eq(104L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(
                        Notification.builder().notificationId(2L).accountId(104L).referenceId(expectedRef).build()
                )));

        scheduler.sendDailyUas7Reminders();

        verify(notificationService, times(1)).createAndPushNotification(
                eq(100L), any(), any(), eq("general"), eq(expectedRef));
        verify(notificationService, times(1)).createAndPushNotification(
                eq(101L), any(), any(), eq("general"), eq(expectedRef));
        verify(notificationService, never()).createAndPushNotification(eq(103L), any(), any(), any(), any());
        verify(notificationService, never()).createAndPushNotification(eq(104L), any(), any(), any(), any());
        verify(notificationService, never()).createAndPushNotification(eq(106L), any(), any(), any(), any());
        verify(dailyUasLogRepository, never()).existsByPatientIdAndScoreDate(eq(17L), any());
        verify(dailyUasLogRepository, never()).existsByPatientIdAndScoreDate(eq(18L), any());
        verify(dailyUasLogRepository, never()).existsByPatientIdAndScoreDate(eq(19L), any());
    }

    @Test
    @DisplayName("[Pagination & Fault Isolation] Processes multiple record pages and continues if one patient fails")
    void sendDailyUas7Reminders_paginatesAndIsolatesPerPatientFailures() {
        Uas7ReminderScheduler scheduler = createScheduler(Instant.parse("2026-12-10T13:00:00Z"));
        LocalDate expectedDate = LocalDate.of(2026, 12, 10);
        String expectedRef = "uas7:2026-12-10";

        MedicalRecord p1 = MedicalRecord.builder()
                .medicalRecordId(1L).patientId(20L).medicalRecordType("MAN").status("in_progress").build();
        MedicalRecord p2 = MedicalRecord.builder()
                .medicalRecordId(2L).patientId(21L).medicalRecordType("MAN").status("in_progress").build();

        when(medicalRecordRepository.findFiltered(null, "MAN", null, PageRequest.of(0, 200)))
                .thenReturn(new PageImpl<>(List.of(p1), PageRequest.of(0, 1), 2));
        when(medicalRecordRepository.findFiltered(null, "MAN", null, PageRequest.of(1, 200)))
                .thenReturn(new PageImpl<>(List.of(p2), PageRequest.of(1, 1), 2));

        when(dailyUasLogRepository.existsByPatientIdAndScoreDate(20L, expectedDate)).thenReturn(false);
        when(dailyUasLogRepository.existsByPatientIdAndScoreDate(21L, expectedDate)).thenReturn(false);

        when(userAccountRepository.findByPerson_PersonId(20L))
                .thenReturn(Optional.of(UserAccount.builder().accountId(200L).active(true).build()));
        when(userAccountRepository.findByPerson_PersonId(21L))
                .thenReturn(Optional.of(UserAccount.builder().accountId(201L).active(true).build()));

        when(userNotificationSettingRepository.findByAccountId(200L)).thenReturn(Optional.empty());
        when(userNotificationSettingRepository.findByAccountId(201L)).thenReturn(Optional.empty());

        when(notificationRepository.findByAccountIdOrderByCreatedAtDescNotificationIdDesc(eq(200L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));
        when(notificationRepository.findByAccountIdOrderByCreatedAtDescNotificationIdDesc(eq(201L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        doThrow(new RuntimeException("FCM timeout"))
                .when(notificationService).createAndPushNotification(eq(200L), any(), any(), any(), any());

        assertThatCode(scheduler::sendDailyUas7Reminders).doesNotThrowAnyException();

        verify(notificationService).createAndPushNotification(
                eq(200L), any(), any(), eq("general"), eq(expectedRef));
        verify(notificationService).createAndPushNotification(
                eq(201L), any(), any(), eq("general"), eq(expectedRef));
    }
}
