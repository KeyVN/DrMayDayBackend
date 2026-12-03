package com.example.drmayday.features.media.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AttachmentUrlSignerTest {

    private static final String SECRET = "test-jwt-secret-key-for-hmac-signing-2026";

    @Test
    @DisplayName("Ky va xac minh URL hop le thanh cong voi ca dau ? va &")
    void appendSignatureAndVerify_validUrl_succeeds() {
        AttachmentUrlSigner signer = new AttachmentUrlSigner(SECRET, 3600);
        long before = Instant.now().getEpochSecond();

        String signedPlain = signer.appendSignature("http://localhost:8080/api/v1/image-attachments/12/content", 12L);
        assertTrue(signedPlain.startsWith("http://localhost:8080/api/v1/image-attachments/12/content?exp="));
        Map<String, String> params = parseQueryParams(signedPlain);
        long exp = Long.parseLong(params.get("exp"));
        assertTrue(exp >= before + 3600);
        assertDoesNotThrow(() -> signer.verify(12L, exp, params.get("sig")));

        String signedWithQuery = signer.appendSignature("/api/v1/image-attachments/12/content?foo=bar", 12L);
        assertTrue(signedWithQuery.startsWith("/api/v1/image-attachments/12/content?foo=bar&exp="));
        Map<String, String> queryParams = parseQueryParams(signedWithQuery);
        assertDoesNotThrow(() -> signer.verify(12L, Long.parseLong(queryParams.get("exp")), queryParams.get("sig")));
    }

    @Test
    @DisplayName("Gioi han TTL toi thieu 60 giay va bo qua baseUrl rong/null")
    void constructor_clampsMinimumTtlAndSkipsBlankBaseUrl() {
        AttachmentUrlSigner signer = new AttachmentUrlSigner(SECRET, 5);
        assertEquals(60L, signer.getTtlSeconds());
        assertNull(signer.appendSignature(null, 12L));
        assertEquals("  ", signer.appendSignature("  ", 12L));
        assertEquals("/api/v1/image-attachments/12/content",
                signer.appendSignature("/api/v1/image-attachments/12/content", null));
    }

    @Test
    @DisplayName("Tu choi URL da het han voi ma 3002 (TOKEN_EXPIRED)")
    void verify_expiredTimestamp_throwsTokenExpired() {
        AttachmentUrlSigner signer = new AttachmentUrlSigner(SECRET, 3600);
        long expiredExp = Instant.now().getEpochSecond() - 10;
        String validSigForExpiredTime = signer.sign(12L, expiredExp);

        AppException ex = assertThrows(AppException.class,
                () -> signer.verify(12L, expiredExp, validSigForExpiredTime));
        assertEquals(ErrorCode.TOKEN_EXPIRED, ex.getErrorCode());
        assertEquals("3002", ex.getErrorCode().getCode());
    }

    @Test
    @DisplayName("Tu choi chu ky bi sua voi ma 3001 (TOKEN_INVALID)")
    void verify_tamperedSignature_throwsTokenInvalid() {
        AttachmentUrlSigner signer = new AttachmentUrlSigner(SECRET, 3600);
        String signed = signer.appendSignature("/api/v1/image-attachments/12/content", 12L);
        Map<String, String> params = parseQueryParams(signed);
        long exp = Long.parseLong(params.get("exp"));
        String sig = params.get("sig");
        String tamperedSig = (sig.charAt(0) == 'A' ? 'B' : 'A') + sig.substring(1);

        AppException ex = assertThrows(AppException.class,
                () -> signer.verify(12L, exp, tamperedSig));
        assertEquals(ErrorCode.TOKEN_INVALID, ex.getErrorCode());
        assertEquals("3001", ex.getErrorCode().getCode());
    }

    @Test
    @DisplayName("Tu choi khi doi attachmentId khac voi chu ky voi ma 3001 (TOKEN_INVALID)")
    void verify_differentAttachmentId_throwsTokenInvalid() {
        AttachmentUrlSigner signer = new AttachmentUrlSigner(SECRET, 3600);
        String signed = signer.appendSignature("/api/v1/image-attachments/12/content", 12L);
        Map<String, String> params = parseQueryParams(signed);
        long exp = Long.parseLong(params.get("exp"));

        AppException ex = assertThrows(AppException.class,
                () -> signer.verify(99L, exp, params.get("sig")));
        assertEquals(ErrorCode.TOKEN_INVALID, ex.getErrorCode());
        assertEquals("3001", ex.getErrorCode().getCode());
    }

    @Test
    @DisplayName("Tu choi khi thieu hoac rong tham so verify voi ma 3001 (TOKEN_INVALID)")
    void verify_missingOrBlankParams_throwsTokenInvalid() {
        AttachmentUrlSigner signer = new AttachmentUrlSigner(SECRET, 3600);
        long futureExp = Instant.now().getEpochSecond() + 300;
        String sig = signer.sign(12L, futureExp);

        assertEquals(ErrorCode.TOKEN_INVALID, assertThrows(AppException.class,
                () -> signer.verify(null, futureExp, sig)).getErrorCode());
        assertEquals(ErrorCode.TOKEN_INVALID, assertThrows(AppException.class,
                () -> signer.verify(12L, null, sig)).getErrorCode());
        assertEquals(ErrorCode.TOKEN_INVALID, assertThrows(AppException.class,
                () -> signer.verify(12L, futureExp, null)).getErrorCode());
        assertEquals(ErrorCode.TOKEN_INVALID, assertThrows(AppException.class,
                () -> signer.verify(12L, futureExp, "   ")).getErrorCode());
    }

    @Test
    @DisplayName("Tu choi khoi tao khi JWT_SECRET thieu, rong hoac ngan hon 32 bytes (fail-secure)")
    void constructor_blankOrShortSecret_throwsIllegalStateException() {
        assertThrows(IllegalStateException.class, () -> new AttachmentUrlSigner(null, 3600));
        assertThrows(IllegalStateException.class, () -> new AttachmentUrlSigner("   ", 3600));
        assertThrows(IllegalStateException.class, () -> new AttachmentUrlSigner("too-short-secret", 3600));
    }

    private Map<String, String> parseQueryParams(String url) {
        String query = URI.create(url).getRawQuery();
        Map<String, String> map = new HashMap<>();
        if (query == null) {
            return map;
        }
        for (String pair : query.split("&")) {
            int idx = pair.indexOf('=');
            if (idx > 0) {
                map.put(pair.substring(0, idx), pair.substring(idx + 1));
            }
        }
        return map;
    }
}
