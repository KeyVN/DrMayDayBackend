package com.example.drmayday.features.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.email")
public record EmailOtpProperties(
        String provider,
        String apiKey,
        String fromEmail,
        String fromName,
        String brevoApiUrl,
        String resendApiUrl,
        String webhookUrl,
        String subject
) {
    public static final String DEFAULT_BREVO_API_URL = "https://api.brevo.com/v3/smtp/email";
    public static final String DEFAULT_RESEND_API_URL = "https://api.resend.com/emails";
    public static final String DEFAULT_SUBJECT = "Ma xac thuc khoi phuc mat khau DrMayDay";

    public EmailOtpProperties {
        provider = (provider == null || provider.isBlank()) ? "brevo" : provider.trim();
        apiKey = apiKey == null ? "" : apiKey.trim();
        fromEmail = fromEmail == null ? "" : fromEmail.trim();
        fromName = (fromName == null || fromName.isBlank()) ? "DrMayDay" : fromName.trim();
        brevoApiUrl = (brevoApiUrl == null || brevoApiUrl.isBlank()) ? DEFAULT_BREVO_API_URL : brevoApiUrl.trim();
        resendApiUrl = (resendApiUrl == null || resendApiUrl.isBlank()) ? DEFAULT_RESEND_API_URL : resendApiUrl.trim();
        webhookUrl = webhookUrl == null ? "" : webhookUrl.trim();
        subject = (subject == null || subject.isBlank()) ? DEFAULT_SUBJECT : subject.trim();
    }
}
