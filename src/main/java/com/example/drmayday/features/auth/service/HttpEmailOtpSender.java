package com.example.drmayday.features.auth.service;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.features.auth.config.EmailOtpProperties;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Primary {@link EmailOtpSender} using HTTPS APIs (Brevo, Resend, or Google Apps Script webhook)
 * via {@link RestClient}, falling back to {@link SpringMailEmailOtpSender} only if HTTPS email credentials are unset.
 */
@Component
@Primary
public class HttpEmailOtpSender implements EmailOtpSender {

    private static final Logger log = LoggerFactory.getLogger(HttpEmailOtpSender.class);
    private static final String PROVIDER_BREVO = "brevo";
    private static final String PROVIDER_RESEND = "resend";
    private static final String PROVIDER_WEBHOOK = "webhook";

    private final RestClient restClient;
    private final EmailOtpProperties properties;
    private final @Nullable SpringMailEmailOtpSender springMailFallback;

    @Autowired
    public HttpEmailOtpSender(
            RestClient.Builder restClientBuilder,
            EmailOtpProperties properties,
            @Autowired(required = false) @Nullable SpringMailEmailOtpSender springMailFallback) {
        this.restClient = Objects.requireNonNull(restClientBuilder, "restClientBuilder must not be null").build();
        this.properties = Objects.requireNonNull(properties, "properties must not be null");
        this.springMailFallback = springMailFallback;
    }

    @Override
    public boolean isAvailable() {
        if (isHttpConfigured()) {
            return true;
        }
        return springMailFallback != null && springMailFallback.isAvailable();
    }

    @Override
    public void send(String email, String code, long expirationMinutes) {
        if (isHttpConfigured()) {
            sendViaHttpsProvider(email, code, expirationMinutes);
            return;
        }
        if (springMailFallback != null && springMailFallback.isAvailable()) {
            springMailFallback.send(email, code, expirationMinutes);
            return;
        }
        throw new AppException(ErrorCode.INTERNAL_SERVER_ERROR, "Dịch vụ gửi email chưa khả dụng");
    }

    private boolean isHttpConfigured() {
        String provider = properties.provider().toLowerCase(Locale.ROOT);
        if (PROVIDER_WEBHOOK.equals(provider)) {
            return !properties.webhookUrl().isBlank() && !properties.apiKey().isBlank();
        }
        boolean supportedProvider = PROVIDER_BREVO.equals(provider) || PROVIDER_RESEND.equals(provider);
        return supportedProvider && !properties.apiKey().isBlank() && !properties.fromEmail().isBlank();
    }

    private void sendViaHttpsProvider(String email, String code, long expirationMinutes) {
        String provider = properties.provider().toLowerCase(Locale.ROOT);
        String textContent = buildTextContent(code, expirationMinutes);
        String htmlContent = buildHtmlContent(code, expirationMinutes);

        try {
            if (PROVIDER_WEBHOOK.equals(provider)) {
                sendWithWebhook(email, textContent, htmlContent);
            } else if (PROVIDER_RESEND.equals(provider)) {
                sendWithResend(email, textContent, htmlContent);
            } else {
                sendWithBrevo(email, textContent, htmlContent);
            }
        } catch (AppException ex) {
            throw ex;
        } catch (RestClientException ex) {
            log.error("HTTP email OTP delivery failed via provider={}: {}", provider, ex.getMessage());
            throw new AppException(ErrorCode.INTERNAL_SERVER_ERROR, "Không thể gửi email đặt lại mật khẩu");
        }
    }

    private void sendWithWebhook(String toEmail, String textContent, String htmlContent) {
        Map<String, Object> body = Map.of(
                "secret", properties.apiKey(),
                "to", toEmail,
                "subject", properties.subject(),
                "text", textContent,
                "html", htmlContent,
                "fromName", properties.fromName()
        );

        ResponseEntity<String> response = restClient.post()
                .uri(properties.webhookUrl())
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .toEntity(String.class);

        if (response.getStatusCode().is3xxRedirection() && response.getHeaders().getLocation() != null) {
            URI redirectUri = response.getHeaders().getLocation();
            response = restClient.get()
                    .uri(redirectUri)
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .toEntity(String.class);
        }

        String responseBody = response.getBody();
        if (responseBody != null && responseBody.replaceAll("\\s+", "").contains("\"ok\":false")) {
            log.error("Webhook email OTP provider rejected delivery request");
            throw new AppException(ErrorCode.INTERNAL_SERVER_ERROR, "Không thể gửi email đặt lại mật khẩu");
        }
    }

    private void sendWithBrevo(String toEmail, String textContent, String htmlContent) {
        Map<String, Object> body = Map.of(
                "sender", Map.of(
                        "name", properties.fromName(),
                        "email", properties.fromEmail()
                ),
                "to", List.of(Map.of("email", toEmail)),
                "subject", properties.subject(),
                "textContent", textContent,
                "htmlContent", htmlContent
        );

        restClient.post()
                .uri(properties.brevoApiUrl())
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .header("api-key", properties.apiKey())
                .body(body)
                .retrieve()
                .toBodilessEntity();
    }

    private void sendWithResend(String toEmail, String textContent, String htmlContent) {
        String fromHeader = String.format(Locale.ROOT, "%s <%s>", properties.fromName(), properties.fromEmail());
        Map<String, Object> body = Map.of(
                "from", fromHeader,
                "to", List.of(toEmail),
                "subject", properties.subject(),
                "text", textContent,
                "html", htmlContent
        );

        restClient.post()
                .uri(properties.resendApiUrl())
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + properties.apiKey())
                .body(body)
                .retrieve()
                .toBodilessEntity();
    }

    private static String buildTextContent(String code, long expirationMinutes) {
        return String.format(
                Locale.ROOT,
                "Ma xac thuc DrMayDay cua ban la %s. Ma co hieu luc trong %d phut.",
                code,
                expirationMinutes
        );
    }

    private static String buildHtmlContent(String code, long expirationMinutes) {
        return String.format(
                Locale.ROOT,
                "<p>Xin chao,</p>"
                        + "<p>Ma xac thuc dat lai mat khau <strong>DrMayDay</strong> cua ban la:</p>"
                        + "<p style=\"font-size:24px;font-weight:bold;letter-spacing:4px;\">%s</p>"
                        + "<p>Ma co hieu luc trong <strong>%d phut</strong>. Neu ban khong yeu cau, vui long bo qua email nay.</p>",
                escapeHtml(code),
                expirationMinutes
        );
    }

    private static String escapeHtml(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
