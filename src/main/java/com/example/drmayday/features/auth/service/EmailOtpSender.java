package com.example.drmayday.features.auth.service;

/**
 * Abstraction for delivering password-reset OTP codes over Email when configured.
 */
public interface EmailOtpSender {

    boolean isAvailable();

    void send(String email, String code, long expirationMinutes);
}
