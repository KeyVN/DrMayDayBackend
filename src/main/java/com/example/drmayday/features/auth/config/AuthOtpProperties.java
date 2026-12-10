package com.example.drmayday.features.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.auth")
public record AuthOtpProperties(
        String otpFallbackMode,
        boolean otpExposeDevCode
) {
    public AuthOtpProperties {
        if (otpFallbackMode == null || otpFallbackMode.isBlank()) {
            otpFallbackMode = "log";
        }
    }
}
