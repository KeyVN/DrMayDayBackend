package com.example.drmayday.features.auth.service;

import com.example.drmayday.entity.UserAccount;

/**
 * Coordinates delivery of password-reset OTP codes across SMS, Email, and safe fallback.
 */
public interface PasswordResetOtpSender {

    void send(UserAccount account, String code, long expirationMinutes);

    default void send(UserAccount account, String code, long expirationMinutes, boolean preferEmail) {
        send(account, code, expirationMinutes);
    }
}
