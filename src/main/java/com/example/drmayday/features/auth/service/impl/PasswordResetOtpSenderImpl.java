package com.example.drmayday.features.auth.service.impl;

import com.example.drmayday.entity.Person;
import com.example.drmayday.entity.UserAccount;
import com.example.drmayday.features.auth.config.AuthOtpProperties;
import com.example.drmayday.features.auth.config.SpeedSmsProperties;
import com.example.drmayday.features.auth.service.EmailOtpSender;
import com.example.drmayday.features.auth.service.FallbackOtpSender;
import com.example.drmayday.features.auth.service.PasswordResetOtpSender;
import com.example.drmayday.features.auth.service.PasswordResetSmsSender;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Routes password-reset OTPs: SpeedSMS when configured -> Email when available -> safe fallback log.
 */
@Component
public class PasswordResetOtpSenderImpl implements PasswordResetOtpSender {

    private final SpeedSmsProperties speedSmsProperties;
    private final PasswordResetSmsSender smsSender;
    private final EmailOtpSender emailOtpSender;
    private final FallbackOtpSender fallbackOtpSender;
    private final AuthOtpProperties authOtpProperties;

    @Autowired
    public PasswordResetOtpSenderImpl(
            SpeedSmsProperties speedSmsProperties,
            PasswordResetSmsSender smsSender,
            EmailOtpSender emailOtpSender,
            FallbackOtpSender fallbackOtpSender,
            AuthOtpProperties authOtpProperties) {
        this.speedSmsProperties = speedSmsProperties;
        this.smsSender = smsSender;
        this.emailOtpSender = emailOtpSender;
        this.fallbackOtpSender = fallbackOtpSender;
        this.authOtpProperties = authOtpProperties;
    }

    @Override
    public void send(UserAccount account, String code, long expirationMinutes) {
        send(account, code, expirationMinutes, false);
    }

    @Override
    public void send(UserAccount account, String code, long expirationMinutes, boolean preferEmail) {
        Person person = account != null ? account.getPerson() : null;
        String phone = person != null ? person.getPhoneNumber() : null;
        String email = person != null ? person.getEmail() : null;

        if (preferEmail && emailOtpSender != null && emailOtpSender.isAvailable() && hasText(email)) {
            emailOtpSender.send(email.trim(), code, expirationMinutes);
            return;
        }

        if (hasText(speedSmsProperties.apiToken()) && hasText(phone)) {
            smsSender.send(phone.trim(), code, expirationMinutes);
            return;
        }

        if (emailOtpSender != null && emailOtpSender.isAvailable() && hasText(email)) {
            emailOtpSender.send(email.trim(), code, expirationMinutes);
            return;
        }

        if (authOtpProperties == null || !"none".equalsIgnoreCase(authOtpProperties.otpFallbackMode())) {
            String target = hasText(email) ? email.trim() : phone;
            fallbackOtpSender.send(target, code, expirationMinutes);
        }
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
