package com.example.drmayday.features.notification.listener;

import com.example.drmayday.entity.UserAccount;
import com.example.drmayday.features.labrequest.event.LabResultRecordedEvent;
import com.example.drmayday.features.notification.service.NotificationService;
import com.example.drmayday.repository.UserAccountRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.event.TransactionalEventListenerFactory;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionDefinition;
import org.springframework.transaction.support.DefaultTransactionStatus;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LabResultNotificationListenerTest {

    @Mock
    private UserAccountRepository userAccountRepository;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private LabResultNotificationListener listener;

    @Test
    @DisplayName("[Happy Path & Deep-Link Lock] Resolves patientPersonId -> accountId and sets type='lab_result', reference_id='patient_lab:' + medicalRecordId")
    void onLabResultRecorded_patientWithAccount_createsDeepLinkNotification() {
        UserAccount patientAccount = UserAccount.builder()
                .accountId(50L)
                .username("0912345678")
                .active(true)
                .build();
        when(userAccountRepository.findByPerson_PersonId(9L)).thenReturn(Optional.of(patientAccount));

        LabResultRecordedEvent event = new LabResultRecordedEvent(
                101L,
                9L,
                21L,
                "IgE toàn phần",
                "185 IU/mL"
        );

        listener.onLabResultRecorded(event);

        ArgumentCaptor<Long> accountCaptor = ArgumentCaptor.forClass(Long.class);
        ArgumentCaptor<String> titleCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> bodyCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> typeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> refCaptor = ArgumentCaptor.forClass(String.class);

        verify(notificationService).createAndDispatchNotification(
                accountCaptor.capture(),
                titleCaptor.capture(),
                bodyCaptor.capture(),
                typeCaptor.capture(),
                refCaptor.capture()
        );

        assertThat(accountCaptor.getValue()).isEqualTo(50L);
        assertThat(titleCaptor.getValue()).isEqualTo("Đã có kết quả xét nghiệm mới");
        assertThat(bodyCaptor.getValue()).contains("IgE toàn phần").contains("185 IU/mL");
        assertThat(typeCaptor.getValue()).isEqualTo("lab_result");
        // Critical Mobile deepLinkRouter.ts invariant: MUST use medicalRecordId (101), NOT labRequestItemId (21)
        assertThat(refCaptor.getValue()).isEqualTo("patient_lab:101");
    }

    @Test
    @DisplayName("[Walk-in Patient] Gracefully no-ops when patient has no UserAccount (taikhoan)")
    void onLabResultRecorded_patientWithoutAccount_noOpsCleanly() {
        when(userAccountRepository.findByPerson_PersonId(99L)).thenReturn(Optional.empty());

        LabResultRecordedEvent event = new LabResultRecordedEvent(
                102L,
                99L,
                35L,
                "CRP",
                "3.1 mg/L"
        );

        assertThatCode(() -> listener.onLabResultRecorded(event))
                .doesNotThrowAnyException();

        verifyNoInteractions(notificationService);
    }

    @Test
    @DisplayName("[Defensive] Null event or missing IDs no-op without throwing")
    void onLabResultRecorded_nullOrIncompleteEvent_noOpsCleanly() {
        assertThatCode(() -> listener.onLabResultRecorded(null)).doesNotThrowAnyException();
        assertThatCode(() -> listener.onLabResultRecorded(
                new LabResultRecordedEvent(null, 9L, 21L, "CRP", "1.0")
        )).doesNotThrowAnyException();

        verifyNoInteractions(userAccountRepository, notificationService);
    }

    @Test
    @DisplayName("[Spring AFTER_COMMIT Wiring] Dispatches on commit / fallback, and skips if transaction rolls back")
    void springApplicationEventPublisher_routesAfterCommitAndSkipsOnRollback() {
        UserAccount patientAccount = UserAccount.builder()
                .accountId(77L)
                .username("0988888888")
                .active(true)
                .build();
        when(userAccountRepository.findByPerson_PersonId(15L)).thenReturn(Optional.of(patientAccount));

        PlatformTransactionManager txManager = new AbstractPlatformTransactionManager() {
            @Override
            protected Object doGetTransaction() {
                return new Object();
            }

            @Override
            protected void doBegin(Object transaction, org.springframework.transaction.TransactionDefinition definition) {
            }

            @Override
            protected void doCommit(DefaultTransactionStatus status) {
            }

            @Override
            protected void doRollback(DefaultTransactionStatus status) {
            }
        };

        try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext()) {
            ctx.register(TransactionalEventListenerFactory.class);
            ctx.registerBean(PlatformTransactionManager.class, () -> txManager);
            ctx.registerBean(UserAccountRepository.class, () -> userAccountRepository);
            ctx.registerBean(NotificationService.class, () -> notificationService);
            ctx.register(LabResultNotificationListener.class);
            ctx.refresh();

            // 1. Rolled-back transaction must NOT trigger notification
            TransactionStatus rbStatus = txManager.getTransaction(new DefaultTransactionDefinition());
            ctx.publishEvent(new LabResultRecordedEvent(999L, 15L, 89L, "CRP", "99.0"));
            txManager.rollback(rbStatus);
            verifyNoInteractions(notificationService);

            // 2. Committed transaction MUST trigger notification after commit
            TransactionStatus okStatus = txManager.getTransaction(new DefaultTransactionDefinition());
            ctx.publishEvent(new LabResultRecordedEvent(303L, 15L, 88L, "ASST", "Dương tính"));
            verifyNoInteractions(notificationService);
            txManager.commit(okStatus);
        }

        verify(notificationService).createAndDispatchNotification(
                77L,
                "Đã có kết quả xét nghiệm mới",
                "Xét nghiệm ASST đã có kết quả: Dương tính",
                "lab_result",
                "patient_lab:303"
        );
    }

    @Test
    @DisplayName("[Isolation] Listener catches unexpected DB/service exceptions so updateLabResult caller never fails")
    void onLabResultRecorded_serviceThrowsUnexpectedException_isolatedCleanly() {
        UserAccount patientAccount = UserAccount.builder()
                .accountId(50L)
                .username("0912345678")
                .active(true)
                .build();
        when(userAccountRepository.findByPerson_PersonId(9L)).thenReturn(Optional.of(patientAccount));
        doThrow(new RuntimeException("DB connection lost"))
                .when(notificationService).createAndDispatchNotification(any(), any(), any(), any(), any());

        assertThatCode(() -> listener.onLabResultRecorded(
                new LabResultRecordedEvent(101L, 9L, 21L, "CRP", "5.0 mg/L")
        )).doesNotThrowAnyException();
    }
}
