package com.example.drmayday.features.auth.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Safe non-throwing fallback OTP logger used when SMS and Email providers are unconfigured.
 */
@Component
public class FallbackOtpSender {

    private static final Logger log = LoggerFactory.getLogger(FallbackOtpSender.class);

    private final Environment environment;

    public FallbackOtpSender(Environment environment) {
        this.environment = environment;
    }

    public void send(String target, String code, long expirationMinutes) {
        if (isDevOrLocalProfile()) {
            log.warn("OTP fallback (dev/local): target={}, otp={}, expiresInMinutes={}",
                    maskTarget(target), code, expirationMinutes);
        } else {
            log.warn("OTP fallback active without SMS/Email provider; OTP suppressed for target={}",
                    maskTarget(target));
        }
    }

    private boolean isDevOrLocalProfile() {
        if (environment == null) {
            return false;
        }
        Set<String> profiles = Arrays.stream(environment.getActiveProfiles())
                .map(profile -> profile.trim().toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
        return !profiles.contains("prod")
                && !profiles.contains("production")
                && (profiles.contains("dev") || profiles.contains("local"));
    }

    static String maskTarget(String target) {
        if (target == null || target.isBlank()) {
            return "***";
        }
        String trimmed = target.trim();
        int atIndex = trimmed.indexOf('@');
        if (atIndex > 1) {
            return trimmed.charAt(0) + "***" + trimmed.substring(atIndex);
        }
        if (trimmed.length() > 4) {
            return "***" + trimmed.substring(trimmed.length() - 4);
        }
        return "***";
    }
}
