package com.example.drmayday.features.auth.dto;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Shared validation and normalization helpers for auth request fields.
 */
public final class AuthValidation {

    public static final String OPTIONAL_EMAIL_REGEX = "^(?:\\s*|[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,})$";
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private AuthValidation() {
    }

    public static String normalizeOptionalEmail(String email) {
        if (email == null) {
            return null;
        }
        String trimmed = email.trim();
        return trimmed.isEmpty() ? null : trimmed.toLowerCase(Locale.ROOT);
    }

    public static boolean isValidEmailFormat(String normalizedEmail) {
        return normalizedEmail != null
                && normalizedEmail.length() <= 255
                && EMAIL_PATTERN.matcher(normalizedEmail).matches();
    }
}
