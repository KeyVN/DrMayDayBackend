package com.example.drmayday.features.notification.listener;

import com.example.drmayday.entity.UserAccount;
import com.example.drmayday.features.notification.service.NotificationService;
import com.example.drmayday.features.prescription.event.PrescriptionCreatedEvent;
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
import org.springframework.transaction.TransactionDefinition;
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
class PrescriptionNotificationListenerTest {

    @Mock
    private UserAccountRepository userAccountRepository;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private PrescriptionNotificationListener listener;

    @Test
    @DisplayName("[Happy Path & Deep-Link Lock] Resolves patientPersonId -> accountId and sets type='general', reference_id='rx:' + medicalRecordId")
    void onPrescriptionCreated_patientWithAccount_createsDeepLinkNotification() {
        UserAccount patientAccount = UserAccount.builder()
                .accountId(50L)
                .username("0912345678")
                .active(true)
                .build();
        when(userAccountRepository.findByPerson_PersonId(9L)).thenReturn(Optional.of(patientAccount));

        PrescriptionCreatedEvent event = new PrescriptionCreatedEvent(101L, 9L, 300L, 3);

        listener.onPrescriptionCreated(event);

        ArgumentCaptor<Long> accountCaptor = ArgumentCaptor.forClass(Long.class);
        ArgumentCaptor<String> titleCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> bodyCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> typeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> refCaptor = ArgumentCaptor.forClass(String.class);

        verify(notificationService).createAndPushNotification(
                accountCaptor.capture(),
                titleCaptor.capture(),
                bodyCaptor.capture(),
                typeCaptor.capture(),
                refCaptor.capture()
        );

        assertThat(accountCaptor.getValue()).isEqualTo(50L);
        assertThat(titleCaptor.getValue()).isEqualTo("Bạn có đơn thuốc mới");
        assertThat(bodyCaptor.getValue()).contains("3 loại thuốc");
        assertThat(typeCaptor.getValue()).isEqualTo("general");
        assertThat(refCaptor.getValue()).isEqualTo("rx:101");
    }

    @Test
    @DisplayName("[Walk-in Patient] Gracefully no-ops when patient has no UserAccount")
    void onPrescriptionCreated_patientWithoutAccount_noOpsCleanly() {
        when(userAccountRepository.findByPerson_PersonId(99L)).thenReturn(Optional.empty());

        assertThatCode(() -> listener.onPrescriptionCreated(new PrescriptionCreatedEvent(102L, 99L, 301L, 2)))
                .doesNotThrowAnyException();

        verifyNoInteractions(notificationService);
    }

    @Test
    @DisplayName("[Defensive] Null event or missing IDs no-op without throwing")
    void onPrescriptionCreated_nullOrIncompleteEvent_noOpsCleanly() {
        assertThatCode(() -> listener.onPrescriptionCreated(null)).doesNotThrowAnyException();
        assertThatCode(() -> listener.onPrescriptionCreated(new PrescriptionCreatedEvent(null, 9L, 301L, 1)))
                .doesNotThrowAnyException();
        assertThatCode(() -> listener.onPrescriptionCreated(new PrescriptionCreatedEvent(101L, null, 301L, 1)))
                .doesNotThrowAnyException();

        verifyNoInteractions(userAccountRepository, notificationService);
    }

    @Test
    @DisplayName("[Spring AFTER_COMMIT Wiring] Dispatches on commit and skips if transaction rolls back")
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
            protected void doBegin(Object transaction, TransactionDefinition definition) {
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
            ctx.register(PrescriptionNotificationListener.class);
            ctx.refresh();

            // 1. Rolled-back transaction must NOT trigger notification
            TransactionStatus rbStatus = txManager.getTransaction(new DefaultTransactionDefinition());
            ctx.publishEvent(new PrescriptionCreatedEvent(999L, 15L, 500L, 2));
            txManager.rollback(rbStatus);
            verifyNoInteractions(notificationService);

            // 2. Committed transaction MUST trigger notification after commit
            TransactionStatus okStatus = txManager.getTransaction(new DefaultTransactionDefinition());
            ctx.publishEvent(new PrescriptionCreatedEvent(303L, 15L, 501L, 0));
            verifyNoInteractions(notificationService);
            txManager.commit(okStatus);
        }

        verify(notificationService).createAndPushNotification(
                77L,
                "Bạn có đơn thuốc mới",
                "Bác sĩ vừa kê đơn thuốc mới cho bạn.",
                "general",
                "rx:303"
        );
    }

    @Test
    @DisplayName("[Isolation] Listener catches unexpected DB/service exceptions so prescription caller never fails")
    void onPrescriptionCreated_serviceThrowsUnexpectedException_isolatedCleanly() {
        UserAccount patientAccount = UserAccount.builder()
                .accountId(50L)
                .username("0912345678")
                .active(true)
                .build();
        when(userAccountRepository.findByPerson_PersonId(9L)).thenReturn(Optional.of(patientAccount));
        doThrow(new RuntimeException("DB connection lost"))
                .when(notificationService).createAndPushNotification(any(), any(), any(), any(), any());

        assertThatCode(() -> listener.onPrescriptionCreated(new PrescriptionCreatedEvent(101L, 9L, 300L, 2)))
                .doesNotThrowAnyException();
    }
}
