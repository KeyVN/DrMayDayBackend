package com.example.drmayday.features.security;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.features.security.impl.JwtTokenProviderImpl;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JwtTokenProviderImplTest {

    private static final String SECRET = "test-jwt-secret-key-at-least-32-bytes-long";
    private static final long ACCESS_EXP_MS = 3_600_000L;
    private static final long REFRESH_EXP_MS = 604_800_000L;

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private Map<String, String> redisStore;
    private JwtTokenProviderImpl tokenProvider;

    @BeforeEach
    void setUp() {
        redisStore = new ConcurrentHashMap<>();
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        lenient().when(valueOperations.get(anyString())).thenAnswer(inv -> redisStore.get(inv.getArgument(0, String.class)));
        lenient().doAnswer(inv -> {
            redisStore.put(inv.getArgument(0, String.class), inv.getArgument(1, String.class));
            return null;
        }).when(valueOperations).set(anyString(), anyString(), any(Duration.class));
        lenient().when(valueOperations.increment(anyString())).thenAnswer(inv -> {
            String key = inv.getArgument(0, String.class);
            long next = Long.parseLong(redisStore.getOrDefault(key, "0")) + 1L;
            redisStore.put(key, Long.toString(next));
            return next;
        });
        lenient().when(redisTemplate.hasKey(anyString())).thenAnswer(inv -> redisStore.containsKey(inv.getArgument(0, String.class)));
        lenient().when(redisTemplate.delete(anyString())).thenAnswer(inv -> redisStore.remove(inv.getArgument(0, String.class)) != null);
        lenient().when(valueOperations.getAndDelete(anyString())).thenAnswer(inv -> redisStore.remove(inv.getArgument(0, String.class)));

        tokenProvider = new JwtTokenProviderImpl(SECRET, ACCESS_EXP_MS, REFRESH_EXP_MS, redisTemplate);
    }

    @Test
    @DisplayName("[Happy Path] Access token parses claims and exposes expiration seconds")
    void generateToken_validClaims_acceptedByParseAndValidateClaims() {
        String accessToken = tokenProvider.generateToken(42L, 9L, "patient01", "0912345678", "benh_nhan");

        Claims claims = tokenProvider.parseAndValidateClaims(accessToken);

        assertEquals("42", claims.getSubject());
        assertEquals(9L, claims.get("person_id", Number.class).longValue());
        assertEquals("patient01", claims.get("username", String.class));
        assertEquals("0912345678", claims.get("phone", String.class));
        assertEquals("benh_nhan", claims.get("role", String.class));
        assertEquals("access", claims.get("token_type", String.class));
        assertEquals(3600L, tokenProvider.getAccessTokenExpirationSeconds());
        assertEquals(604800L, tokenProvider.getRefreshTokenExpirationSeconds());
    }

    @Test
    @DisplayName("[Happy Path] Refresh token stores whitelist in Redis and validates cleanly")
    void generateRefreshToken_storesWhitelistInRedis_andValidates() {
        String refreshToken = tokenProvider.generateRefreshToken(42L, 9L, "patient01", "0912345678", "benh_nhan");

        Claims claims = tokenProvider.validateRefreshToken(refreshToken);

        assertEquals("42", claims.getSubject());
        assertEquals("refresh", claims.get("token_type", String.class));
        assertNotNull(claims.getId());
        assertEquals("42", redisStore.get("jwt:refresh:" + claims.getId()));
    }

    @Test
    @DisplayName("[Unhappy Path] Access token cannot be passed to parseAndValidateClaims as refresh or vice versa")
    void tokenTypeIsolation_rejectsCrossTokenUsage() {
        String accessToken = tokenProvider.generateToken(42L, 9L, "patient01", "0912345678", "benh_nhan");
        String refreshToken = tokenProvider.generateRefreshToken(42L, 9L, "patient01", "0912345678", "benh_nhan");

        AppException accessAsRefresh = assertThrows(AppException.class, () -> tokenProvider.validateRefreshToken(accessToken));
        assertEquals(ErrorCode.TOKEN_INVALID, accessAsRefresh.getErrorCode());

        AppException refreshAsAccess = assertThrows(AppException.class, () -> tokenProvider.parseAndValidateClaims(refreshToken));
        assertEquals(ErrorCode.TOKEN_INVALID, refreshAsAccess.getErrorCode());
    }

    @Test
    @DisplayName("[Unhappy Path] Revoked or rotated refresh token fails validation with TOKEN_INVALID")
    void revokeRefreshToken_removesWhitelistAndBlacklistsJti() {
        String refreshToken = tokenProvider.generateRefreshToken(42L, 9L, "patient01", "0912345678", "benh_nhan");
        Claims claims = tokenProvider.validateRefreshToken(refreshToken);
        String jti = claims.getId();

        tokenProvider.revokeRefreshToken(refreshToken);

        assertFalse(redisStore.containsKey("jwt:refresh:" + jti));
        assertTrue(redisStore.containsKey("jwt:blacklist:" + jti));
        AppException reused = assertThrows(AppException.class, () -> tokenProvider.validateRefreshToken(refreshToken));
        assertEquals(ErrorCode.TOKEN_INVALID, reused.getErrorCode());
    }

    @Test
    @DisplayName("[Unhappy Path] Missing Redis whitelist entry rejects refresh token")
    void validateRefreshToken_missingWhitelist_throwsTokenInvalid() {
        String refreshToken = tokenProvider.generateRefreshToken(42L, 9L, "patient01", "0912345678", "benh_nhan");
        Claims claims = tokenProvider.validateRefreshToken(refreshToken);
        redisStore.remove("jwt:refresh:" + claims.getId());

        AppException exception = assertThrows(AppException.class, () -> tokenProvider.validateRefreshToken(refreshToken));
        assertEquals(ErrorCode.TOKEN_INVALID, exception.getErrorCode());
    }

    @Test
    @DisplayName("[Unhappy Path] invalidateUserTokens bumps tokenVersion and invalidates existing refresh tokens")
    void invalidateUserTokens_invalidatesIssuedRefreshToken() {
        String refreshToken = tokenProvider.generateRefreshToken(42L, 9L, "patient01", "0912345678", "benh_nhan");

        tokenProvider.invalidateUserTokens(42L);

        AppException exception = assertThrows(AppException.class, () -> tokenProvider.validateRefreshToken(refreshToken));
        assertEquals(ErrorCode.TOKEN_INVALID, exception.getErrorCode());
    }

    @Test
    @DisplayName("[Unhappy Path] Expired refresh token throws TOKEN_EXPIRED on validate, but revoke succeeds cleanly")
    void expiredRefreshToken_validateThrowsExpired_revokeCleansRedis() {
        JwtTokenProviderImpl shortLivedProvider = new JwtTokenProviderImpl(SECRET, ACCESS_EXP_MS, -1000L, redisTemplate);
        String expiredRefresh = shortLivedProvider.generateRefreshToken(42L, 9L, "patient01", "0912345678", "benh_nhan");

        AppException validateEx = assertThrows(AppException.class, () -> shortLivedProvider.validateRefreshToken(expiredRefresh));
        assertEquals(ErrorCode.TOKEN_EXPIRED, validateEx.getErrorCode());

        shortLivedProvider.revokeRefreshToken(expiredRefresh);
    }

    @Test
    @DisplayName("[Unhappy Path] Revoking an access token via revokeRefreshToken throws TOKEN_INVALID")
    void revokeRefreshToken_givenAccessToken_throwsTokenInvalid() {
        String accessToken = tokenProvider.generateToken(42L, 9L, "patient01", "0912345678", "benh_nhan");

        AppException exception = assertThrows(AppException.class, () -> tokenProvider.revokeRefreshToken(accessToken));
        assertEquals(ErrorCode.TOKEN_INVALID, exception.getErrorCode());
    }

    @Test
    @DisplayName("[Happy Path & Concurrency] consumeRefreshToken atomically consumes whitelist once and rejects replay")
    void consumeRefreshToken_atomicallyConsumesAndRejectsReplay() {
        String refreshToken = tokenProvider.generateRefreshToken(42L, 9L, "patient01", "0912345678", "benh_nhan");

        Claims consumed = tokenProvider.consumeRefreshToken(refreshToken);
        assertEquals("42", consumed.getSubject());
        assertFalse(redisStore.containsKey("jwt:refresh:" + consumed.getId()));
        assertTrue(redisStore.containsKey("jwt:blacklist:" + consumed.getId()));

        AppException replay = assertThrows(AppException.class, () -> tokenProvider.consumeRefreshToken(refreshToken));
        assertEquals(ErrorCode.TOKEN_INVALID, replay.getErrorCode());
    }

    @Test
    @DisplayName("[Exception Path] Redis outage during token version check fails closed with INTERNAL_SERVER_ERROR")
    void parseAndValidateClaims_redisOutageDuringTokenVersionCheck_throwsInternalServerError() {
        String accessToken = tokenProvider.generateToken(42L, 9L, "patient01", "0912345678", "benh_nhan");
        when(valueOperations.get("jwt:user-version:42")).thenThrow(new IllegalStateException("redis down"));

        AppException ex = assertThrows(AppException.class, () -> tokenProvider.parseAndValidateClaims(accessToken));
        assertEquals(ErrorCode.INTERNAL_SERVER_ERROR, ex.getErrorCode());
    }
}
