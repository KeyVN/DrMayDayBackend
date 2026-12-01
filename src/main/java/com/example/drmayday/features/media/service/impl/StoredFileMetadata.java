package com.example.drmayday.features.media.service.impl;

import java.util.Locale;

final class StoredFileMetadata {

    private static final int MAX_ORIGINAL_NAME_LENGTH = 255;
    private static final int MAX_FORMAT_LENGTH = 50;

    private StoredFileMetadata() {
    }

    static String sanitizeFilename(String rawName) {
        if (rawName == null || rawName.isBlank()) {
            return "attachment.bin";
        }
        String normalizedSlashes = rawName.replace('\\', '/');
        String baseName = normalizedSlashes.substring(normalizedSlashes.lastIndexOf('/') + 1).trim();
        baseName = baseName.replaceAll("[\\r\\n\\x00]", "");
        if (baseName.isEmpty() || ".".equals(baseName) || "..".equals(baseName)) {
            return "attachment.bin";
        }
        if (baseName.length() > MAX_ORIGINAL_NAME_LENGTH) {
            int dotIdx = baseName.lastIndexOf('.');
            if (dotIdx > 0 && baseName.length() - dotIdx <= 20) {
                String ext = baseName.substring(dotIdx);
                return baseName.substring(0, MAX_ORIGINAL_NAME_LENGTH - ext.length()) + ext;
            }
            return baseName.substring(0, MAX_ORIGINAL_NAME_LENGTH);
        }
        return baseName;
    }

    static String extension(String filename, String contentType) {
        int dotIdx = filename.lastIndexOf('.');
        if (dotIdx >= 0 && dotIdx < filename.length() - 1) {
            String ext = filename.substring(dotIdx + 1).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
            if (!ext.isEmpty()) {
                return truncate(ext, 20);
            }
        }
        if (contentType != null && contentType.contains("/")) {
            String subtype = contentType.substring(contentType.indexOf('/') + 1).toLowerCase(Locale.ROOT);
            int paramIdx = subtype.indexOf(';');
            if (paramIdx >= 0) {
                subtype = subtype.substring(0, paramIdx);
            }
            subtype = subtype.replaceAll("[^a-z0-9]", "");
            if (!subtype.isEmpty() && !"octetstream".equals(subtype)) {
                return truncate(subtype, 20);
            }
        }
        return "";
    }

    static String format(String extension, String contentType) {
        if (!extension.isEmpty()) {
            return truncate(extension, MAX_FORMAT_LENGTH);
        }
        if (contentType != null && !contentType.isBlank()) {
            return truncate(contentType.trim(), MAX_FORMAT_LENGTH);
        }
        return "bin";
    }

    static String mediaType(String contentType, String extension) {
        if (contentType != null) {
            String lower = contentType.toLowerCase(Locale.ROOT);
            if (lower.startsWith("image/")) {
                return "IMAGE";
            }
            if (lower.startsWith("video/")) {
                return "VIDEO";
            }
            if (lower.startsWith("audio/")) {
                return "AUDIO";
            }
        }
        if (extension.matches("jpg|jpeg|png|gif|webp|bmp|heic|heif")) {
            return "IMAGE";
        }
        if (extension.matches("mp4|mov|avi|mkv|webm")) {
            return "VIDEO";
        }
        return "DOCUMENT";
    }

    private static String truncate(String value, int maxLength) {
        return value.length() > maxLength ? value.substring(0, maxLength) : value;
    }
}
