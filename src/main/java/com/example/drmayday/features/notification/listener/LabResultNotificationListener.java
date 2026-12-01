package com.example.drmayday.features.notification.listener;

import com.example.drmayday.entity.UserAccount;
import com.example.drmayday.features.labrequest.event.LabResultRecordedEvent;
import com.example.drmayday.features.notification.service.NotificationService;
import com.example.drmayday.repository.UserAccountRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Optional;

/**
 * Listens for {@link LabResultRecordedEvent} after transaction commit and creates a `lab_result`
 * notification whose `reference_id` strictly matches Mobile's `deepLinkRouter.ts` (`patient_lab:<medicalRecordId>`).
 */
@Component
public class LabResultNotificationListener {

    private static final Logger log = LoggerFactory.getLogger(LabResultNotificationListener.class);

    private static final String LAB_RESULT_TYPE = "lab_result";
    private static final String PATIENT_LAB_PREFIX = "patient_lab:";
    private static final String DEFAULT_TITLE = "Đã có kết quả xét nghiệm mới";

    private final UserAccountRepository userAccountRepository;
    private final NotificationService notificationService;

    public LabResultNotificationListener(UserAccountRepository userAccountRepository,
                                         NotificationService notificationService) {
        this.userAccountRepository = userAccountRepository;
        this.notificationService = notificationService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onLabResultRecorded(LabResultRecordedEvent event) {
        if (event == null || event.medicalRecordId() == null || event.patientPersonId() == null) {
            return;
        }

        try {
            Optional<UserAccount> accountOpt = userAccountRepository.findByPerson_PersonId(event.patientPersonId());
            if (accountOpt.isEmpty() || accountOpt.get().getAccountId() == null) {
                log.debug("Skipping lab result notification: patientPersonId={} has no UserAccount",
                        event.patientPersonId());
                return;
            }

            String testName = trimToNull(event.testName());
            String displayTestName = testName != null ? testName : "cận lâm sàng";
            String resultValue = trimToNull(event.resultValue());
            String body = resultValue != null
                    ? "Xét nghiệm " + displayTestName + " đã có kết quả: " + resultValue
                    : "Xét nghiệm " + displayTestName + " đã có kết quả mới.";

            String referenceId = PATIENT_LAB_PREFIX + event.medicalRecordId();

            notificationService.createAndDispatchNotification(
                    accountOpt.get().getAccountId(),
                    DEFAULT_TITLE,
                    body,
                    LAB_RESULT_TYPE,
                    referenceId
            );
        } catch (Exception ex) {
            log.warn("Failed to create/dispatch lab result notification [medicalRecordId={}, patientPersonId={}]: {}",
                    event.medicalRecordId(), event.patientPersonId(), ex.getMessage());
        }
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
