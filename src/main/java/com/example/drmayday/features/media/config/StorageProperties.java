package com.example.drmayday.features.media.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for media attachment storage under {@code app.storage.*}.
 */
@ConfigurationProperties(prefix = "app.storage")
public record StorageProperties(
        String provider,
        String uploadDir,
        String urlPrefix,
        Long signedUrlTtlSeconds,
        Cloudinary cloudinary
) {

    public static final String PROVIDER_LOCAL = "local";
    public static final String PROVIDER_CLOUDINARY = "cloudinary";
    public static final String DEFAULT_CLOUDINARY_FOLDER = "drmayday/attachments";

    public StorageProperties {
        provider = (provider == null || provider.isBlank()) ? PROVIDER_LOCAL : provider.trim();
        cloudinary = cloudinary != null
                ? cloudinary
                : new Cloudinary(null, null, null, DEFAULT_CLOUDINARY_FOLDER);
    }

    /**
     * Builds minimal properties configured for Cloudinary storage.
     */
    public static StorageProperties forCloudinary(
            String cloudName,
            String apiKey,
            String apiSecret,
            String folder) {
        return new StorageProperties(
                PROVIDER_CLOUDINARY,
                null,
                null,
                null,
                new Cloudinary(cloudName, apiKey, apiSecret, folder)
        );
    }

    /**
     * Cloudinary API credentials and upload folder settings under {@code app.storage.cloudinary.*}.
     */
    public record Cloudinary(
            String cloudName,
            String apiKey,
            String apiSecret,
            String folder
    ) {
        public Cloudinary {
            cloudName = trimToNull(cloudName);
            apiKey = trimToNull(apiKey);
            apiSecret = trimToNull(apiSecret);
            folder = trimToNull(folder);
        }

        private static String trimToNull(String value) {
            if (value == null) {
                return null;
            }
            String trimmed = value.trim();
            return trimmed.isEmpty() ? null : trimmed;
        }
    }
}
