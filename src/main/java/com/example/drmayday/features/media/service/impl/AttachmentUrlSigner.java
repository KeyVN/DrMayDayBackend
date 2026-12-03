package com.example.drmayday.features.media.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;

/**
 * Signs and verifies short-lived HMAC-SHA256 tokens for attachment content URLs.
 */
@Component
public class AttachmentUrlSigner {

    private static final String HMAC_SHA256 = "HmacSHA256";
    private static final long MIN_TTL_SECONDS = 60L;

    private final byte[] secretBytes;
    private final long ttlSeconds;

    public AttachmentUrlSigner(
            @Value("${jwt.secret}") String secret,
            @Value("${app.storage.signed-url-ttl-seconds:3600}") long ttlSeconds) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET must be configured and non-blank");
        }
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("JWT_SECRET must be at least 32 bytes (256 bits) long");
        }
        this.secretBytes = bytes;
        this.ttlSeconds = Math.max(ttlSeconds, MIN_TTL_SECONDS);
    }

    public String appendSignature(String baseUrl, Long attachmentId) {
        if (baseUrl == null || baseUrl.isBlank() || attachmentId == null) {
            return baseUrl;
        }
        long exp = Instant.now().getEpochSecond() + ttlSeconds;
        String sig = sign(attachmentId, exp);
        String separator = baseUrl.contains("?") ? "&" : "?";
        return baseUrl + separator + "exp=" + exp + "&sig=" + sig;
    }

    public void verify(Long attachmentId, Long exp, String sig) {
        if (attachmentId == null || exp == null || sig == null || sig.isBlank()) {
            throw new AppException(ErrorCode.TOKEN_INVALID, "Chữ ký URL đính kèm không hợp lệ");
        }
        long now = Instant.now().getEpochSecond();
        if (exp < now) {
            throw new AppException(ErrorCode.TOKEN_EXPIRED, "URL đính kèm đã hết hạn");
        }
        String expectedSig = sign(attachmentId, exp);
        boolean valid = MessageDigest.isEqual(
                expectedSig.getBytes(StandardCharsets.UTF_8),
                sig.getBytes(StandardCharsets.UTF_8));
        if (!valid) {
            throw new AppException(ErrorCode.TOKEN_INVALID, "Chữ ký URL đính kèm không hợp lệ");
        }
    }

    String sign(Long attachmentId, long exp) {
        String payload = "attachment:" + attachmentId + ":" + exp;
        try {
            Mac mac = Mac.getInstance(HMAC_SHA256);
            mac.init(new SecretKeySpec(secretBytes, HMAC_SHA256));
            byte[] digest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (Exception ex) {
            throw new IllegalStateException("Không thể tạo chữ ký HMAC cho URL đính kèm", ex);
        }
    }

    long getTtlSeconds() {
        return ttlSeconds;
    }
}
