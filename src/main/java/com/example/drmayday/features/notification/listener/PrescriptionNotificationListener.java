package com.example.drmayday.features.notification.listener;

import com.example.drmayday.entity.UserAccount;
import com.example.drmayday.features.notification.service.NotificationService;
import com.example.drmayday.features.prescription.event.PrescriptionCreatedEvent;
import com.example.drmayday.repository.UserAccountRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Optional;

/**
 * Listens for {@link PrescriptionCreatedEvent} after transaction commit and creates a `general`
 * notification whose `reference_id` matches Mobile's `deepLinkRouter.ts` (`rx:<medicalRecordId>`).
 */
@Component
public class PrescriptionNotificationListener {

    private static final Logger log = LoggerFactory.getLogger(PrescriptionNotificationListener.class);

    private static final String NOTIFICATION_TYPE = "general";
    private static final String RX_PREFIX = "rx:";
    private static final String DEFAULT_TITLE = "Bạn có đơn thuốc mới";

    private final UserAccountRepository userAccountRepository;
    private final NotificationService notificationService;

    public PrescriptionNotificationListener(UserAccountRepository userAccountRepository,
                                            NotificationService notificationService) {
        this.userAccountRepository = userAccountRepository;
        this.notificationService = notificationService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onPrescriptionCreated(PrescriptionCreatedEvent event) {
        if (event == null || event.medicalRecordId() == null || event.patientPersonId() == null) {
            return;
        }

        try {
            Optional<UserAccount> accountOpt = userAccountRepository.findByPerson_PersonId(event.patientPersonId());
            if (accountOpt.isEmpty() || accountOpt.get().getAccountId() == null) {
                log.debug("Skipping prescription notification: patientPersonId={} has no UserAccount",
                        event.patientPersonId());
                return;
            }

            String body = event.itemCount() > 0
                    ? "Bác sĩ vừa kê đơn thuốc mới gồm " + event.itemCount() + " loại thuốc cho bạn."
                    : "Bác sĩ vừa kê đơn thuốc mới cho bạn.";
            String referenceId = RX_PREFIX + event.medicalRecordId();

            notificationService.createAndPushNotification(
                    accountOpt.get().getAccountId(),
                    DEFAULT_TITLE,
                    body,
                    NOTIFICATION_TYPE,
                    referenceId
            );
        } catch (Exception ex) {
            log.warn("Failed to create/push prescription notification [medicalRecordId={}, patientPersonId={}, prescriptionId={}]: {}",
                    event.medicalRecordId(), event.patientPersonId(), event.prescriptionId(), ex.getMessage());
        }
    }
}
