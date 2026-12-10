package com.example.drmayday.features.auth.service.impl;

import com.example.drmayday.entity.Person;
import com.example.drmayday.entity.UserAccount;
import com.example.drmayday.features.auth.config.AuthOtpProperties;
import com.example.drmayday.features.auth.config.SpeedSmsProperties;
import com.example.drmayday.features.auth.service.EmailOtpSender;
import com.example.drmayday.features.auth.service.FallbackOtpSender;
import com.example.drmayday.features.auth.service.PasswordResetSmsSender;
import com.example.drmayday.features.auth.service.SpringMailEmailOtpSender;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationContext;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PasswordResetOtpSenderImplTest {

    @Mock
    private PasswordResetSmsSender smsSender;

    @Mock
    private EmailOtpSender emailOtpSender;

    @Test
    @DisplayName("[Happy Path] Sends via SpeedSMS when SPEEDSMS_API_TOKEN is configured and phone exists")
    void send_smsConfigured_usesSmsSender() {
        SpeedSmsProperties smsProps = new SpeedSmsProperties("https://api.speedsms.vn", "live-token", 4, "", "%s %d");
        FallbackOtpSender fallback = mock(FallbackOtpSender.class);
        PasswordResetOtpSenderImpl sender = new PasswordResetOtpSenderImpl(
                smsProps, smsSender, emailOtpSender, fallback, new AuthOtpProperties("log", false));

        sender.send(account("0912345678", "patient@mail.com"), "123456", 5L);

        verify(smsSender).send("0912345678", "123456", 5L);
        verify(emailOtpSender, never()).send(anyString(), anyString(), anyLong());
        verify(fallback, never()).send(anyString(), anyString(), anyLong());
    }

    @Test
    @DisplayName("[Alternate Path] Sends via Email when SMS token is blank, EmailOtpSender is available, and account has email")
    void send_smsTokenBlankAndEmailAvailable_usesEmailSender() {
        SpeedSmsProperties smsProps = new SpeedSmsProperties("https://api.speedsms.vn", "", 4, "", "%s %d");
        FallbackOtpSender fallback = mock(FallbackOtpSender.class);
        when(emailOtpSender.isAvailable()).thenReturn(true);
        PasswordResetOtpSenderImpl sender = new PasswordResetOtpSenderImpl(
                smsProps, smsSender, emailOtpSender, fallback, new AuthOtpProperties("log", false));

        sender.send(account("0912345678", "patient@mail.com"), "654321", 5L);

        verify(smsSender, never()).send(anyString(), anyString(), anyLong());
        verify(emailOtpSender).send("patient@mail.com", "654321", 5L);
        verify(fallback, never()).send(anyString(), anyString(), anyLong());
    }

    @Test
    @DisplayName("[Alternate Path] Prefers Email over SpeedSMS when preferEmail is true even if SMS token is set")
    void send_preferEmailTrueAndSmsConfigured_usesEmailSender() {
        SpeedSmsProperties smsProps = new SpeedSmsProperties("https://api.speedsms.vn", "live-token", 4, "", "%s %d");
        FallbackOtpSender fallback = mock(FallbackOtpSender.class);
        when(emailOtpSender.isAvailable()).thenReturn(true);
        PasswordResetOtpSenderImpl sender = new PasswordResetOtpSenderImpl(
                smsProps, smsSender, emailOtpSender, fallback, new AuthOtpProperties("log", false));

        sender.send(account("0912345678", "patient@mail.com"), "777888", 5L, true);

        verify(emailOtpSender).send("patient@mail.com", "777888", 5L);
        verify(smsSender, never()).send(anyString(), anyString(), anyLong());
        verify(fallback, never()).send(anyString(), anyString(), anyLong());
    }

    @Test
    @DisplayName("[Fallback Path] Uses FallbackOtpSender without throwing 500 when SMS token blank and Email unavailable")
    void send_smsTokenBlankAndEmailUnavailable_usesFallbackWithoutThrowing() {
        SpeedSmsProperties smsProps = new SpeedSmsProperties("https://api.speedsms.vn", "   ", 4, "", "%s %d");
        when(emailOtpSender.isAvailable()).thenReturn(false);
        MockEnvironment env = new MockEnvironment().withProperty("spring.profiles.active", "dev");
        env.setActiveProfiles("dev");
        FallbackOtpSender fallback = new FallbackOtpSender(env);
        PasswordResetOtpSenderImpl sender = new PasswordResetOtpSenderImpl(
                smsProps, smsSender, emailOtpSender, fallback, new AuthOtpProperties("log", true));

        assertDoesNotThrow(() -> sender.send(account("0912345678", null), "112233", 5L));

        verify(smsSender, never()).send(anyString(), anyString(), anyLong());
        verify(emailOtpSender, never()).send(anyString(), anyString(), anyLong());
    }

    @Test
    @DisplayName("[Fallback Path] FallbackOtpSender suppresses raw OTP in prod without throwing")
    void fallbackOtpSender_prodProfile_doesNotThrow() {
        MockEnvironment prodEnv = new MockEnvironment();
        prodEnv.setActiveProfiles("prod");
        FallbackOtpSender fallback = new FallbackOtpSender(prodEnv);

        assertDoesNotThrow(() -> fallback.send("patient@mail.com", "999999", 5L));
        assertDoesNotThrow(() -> fallback.send("0912345678", "999999", 5L));
    }

    @Test
    @DisplayName("[Fallback Path] SpringMailEmailOtpSender reports unavailable when spring.mail.host is empty")
    void springMailEmailOtpSender_noMailHost_returnsUnavailable() {
        MockEnvironment env = new MockEnvironment();
        ApplicationContext ctx = mock(ApplicationContext.class);
        SpringMailEmailOtpSender mailSender = new SpringMailEmailOtpSender(env, ctx);

        assertFalse(mailSender.isAvailable());
    }

    private UserAccount account(String phone, String email) {
        return UserAccount.builder()
                .accountId(42L)
                .person(Person.builder()
                        .personId(9L)
                        .fullName("Patient Test")
                        .phoneNumber(phone)
                        .email(email)
                        .build())
                .build();
    }
}
