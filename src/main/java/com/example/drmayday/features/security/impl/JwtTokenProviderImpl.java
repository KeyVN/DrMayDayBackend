package com.example.drmayday.features.security.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.features.security.JwtTokenProvider;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Objects;
import java.util.UUID;

@Component
public class JwtTokenProviderImpl implements JwtTokenProvider {
    private static final Logger log = LoggerFactory.getLogger(JwtTokenProviderImpl.class);

    // Redis key prefixes
    private static final String BLACKLIST_KEY_PREFIX = "jwt:blacklist:";
    private static final String REFRESH_KEY_PREFIX = "jwt:refresh:";
    private static final String USER_VERSION_KEY_PREFIX = "jwt:user-version:";
    private static final String TOKEN_TYPE_CLAIM = "token_type";
    private static final String TOKEN_TYPE_ACCESS = "access";
    private static final String TOKEN_TYPE_REFRESH = "refresh";
    private static final long DEFAULT_REFRESH_EXPIRATION_MS = 604800000L;

    private final SecretKey key;
    private final long accessTokenExpirationMs;
    private final long refreshTokenExpirationMs;
    private final StringRedisTemplate redisTemplate;

    public JwtTokenProviderImpl(
            String secret,
            long accessTokenExpirationMs,
            StringRedisTemplate redisTemplate) {
        this(secret, accessTokenExpirationMs, DEFAULT_REFRESH_EXPIRATION_MS, redisTemplate);
    }

    @Autowired
    public JwtTokenProviderImpl(
            @Value("${jwt.secret}") String secret,
            @Value("${jwt.access-token-expiration-ms:3600000}") long accessTokenExpirationMs,
            @Value("${jwt.refresh-token-expiration-ms:604800000}") long refreshTokenExpirationMs,
            StringRedisTemplate redisTemplate) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET must be configured and non-blank");
        }
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            throw new IllegalStateException("JWT_SECRET must be at least 32 bytes (256 bits) long");
        }
        this.key = Keys.hmacShaKeyFor(keyBytes);
        this.accessTokenExpirationMs = accessTokenExpirationMs;
        this.refreshTokenExpirationMs = refreshTokenExpirationMs;
        this.redisTemplate = redisTemplate;
    }

    @Override
    public String generateToken(Long userId, Long personId, String username, String phoneNumber, String roleName) {
        String jti = UUID.randomUUID().toString();
        return buildJwt(userId, personId, username, phoneNumber, roleName, TOKEN_TYPE_ACCESS, accessTokenExpirationMs, jti);
    }

    @Override
    public String generateRefreshToken(Long userId, Long personId, String username, String phoneNumber, String roleName) {
        String jti = UUID.randomUUID().toString();
        String refreshToken = buildJwt(userId, personId, username, phoneNumber, roleName, TOKEN_TYPE_REFRESH, refreshTokenExpirationMs, jti);
        if (refreshTokenExpirationMs > 0) {
            try {
                redisTemplate.opsForValue().set(
                        REFRESH_KEY_PREFIX + jti,
                        userId.toString(),
                        Duration.ofMillis(refreshTokenExpirationMs)
                );
            } catch (Exception ex) {
                log.error("Unable to store the refresh token in Redis for userId={}", userId, ex);
                throw new AppException(ErrorCode.INTERNAL_SERVER_ERROR);
            }
        }
        return refreshToken;
    }

    private String buildJwt(
            Long userId,
            Long personId,
            String username,
            String phoneNumber,
            String roleName,
            String tokenType,
            long expirationMs,
            String jti) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + expirationMs);

        JwtBuilder tokenBuilder = Jwts.builder()
                .id(jti)
                .subject(Objects.requireNonNull(userId, "userId").toString())
                .claim("user_id", userId)
                .claim("person_id", Objects.requireNonNull(personId, "personId"))
                .claim("phone", phoneNumber)
                .claim("phone_number", phoneNumber)
                .claim("role", roleName)
                .claim("role_name", roleName)
                .claim(TOKEN_TYPE_CLAIM, tokenType)
                .claim("tokenVersion", getTokenVersion(userId))
                .issuedAt(now)
                .expiration(expiryDate);
        if (username != null) {
            tokenBuilder.claim("username", username);
        }
        return tokenBuilder.signWith(key).compact();
    }

    @Override
    public long getAccessTokenExpirationSeconds() {
        return (long) Math.ceil(accessTokenExpirationMs / 1000.0);
    }

    @Override
    public long getRefreshTokenExpirationSeconds() {
        return (long) Math.ceil(refreshTokenExpirationMs / 1000.0);
    }

    @Override
    public void invalidateToken(String token) {
        Claims claims = parseAndValidateClaims(token);
        String jti = claims.getId();
        Date expiration = claims.getExpiration();
        Long userId = getUserId(claims);
        if (jti == null || jti.isBlank() || expiration == null || userId == null) {
            throw new AppException(ErrorCode.TOKEN_INVALID);
        }

        blacklistToken(jti, expiration);
    }

    @Override
    public void invalidateUserTokens(Long userId) {
        if (userId == null) {
            throw new AppException(ErrorCode.USER_NOT_AUTHENTICATED);
        }

        try {
            // Atomically increment the version in Redis, initializing it to 1 if it does not exist.
            redisTemplate.opsForValue().increment(USER_VERSION_KEY_PREFIX + userId);
        } catch (Exception ex) {
            log.error("Unable to update the token version in Redis for userId={}", userId, ex);
            throw new AppException(ErrorCode.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public Claims parseAndValidateClaims(String token) {
        Claims claims = parseSignedClaims(token, false);
        String tokenType = claims.get(TOKEN_TYPE_CLAIM, String.class);
        if (TOKEN_TYPE_REFRESH.equalsIgnoreCase(tokenType)) {
            log.warn("Refresh token cannot be used as an access token");
            throw new AppException(ErrorCode.TOKEN_INVALID);
        }

        validateTokenVersion(claims);

        String jti = claims.getId();
        if (jti != null && isTokenBlacklisted(jti)) {
            log.warn("Token with jti={} is on the Redis blacklist", jti);
            throw new AppException(ErrorCode.TOKEN_INVALID);
        }

        return claims;
    }

    @Override
    public Claims validateRefreshToken(String refreshToken) {
        Claims claims = parseSignedClaims(refreshToken, false);
        if (!TOKEN_TYPE_REFRESH.equalsIgnoreCase(claims.get(TOKEN_TYPE_CLAIM, String.class))) {
            log.warn("Non-refresh token supplied where refresh token was required");
            throw new AppException(ErrorCode.TOKEN_INVALID);
        }

        validateTokenVersion(claims);

        String jti = claims.getId();
        Long userId = getUserId(claims);
        if (jti == null || jti.isBlank() || userId == null) {
            throw new AppException(ErrorCode.TOKEN_INVALID);
        }
        if (isTokenBlacklisted(jti)) {
            log.warn("Refresh token jti={} is on the Redis blacklist", jti);
            throw new AppException(ErrorCode.TOKEN_INVALID);
        }

        String storedUserId = getRefreshTokenOwner(jti);
        if (storedUserId == null || !storedUserId.equals(userId.toString())) {
            log.warn("Refresh token jti={} is missing or rotated in Redis", jti);
            throw new AppException(ErrorCode.TOKEN_INVALID);
        }

        return claims;
    }

    @Override
    public Claims consumeRefreshToken(String refreshToken) {
        Claims claims = parseSignedClaims(refreshToken, false);
        if (!TOKEN_TYPE_REFRESH.equalsIgnoreCase(claims.get(TOKEN_TYPE_CLAIM, String.class))) {
            log.warn("Non-refresh token supplied where refresh token was required");
            throw new AppException(ErrorCode.TOKEN_INVALID);
        }

        validateTokenVersion(claims);

        String jti = claims.getId();
        Long userId = getUserId(claims);
        if (jti == null || jti.isBlank() || userId == null) {
            throw new AppException(ErrorCode.TOKEN_INVALID);
        }
        if (isTokenBlacklisted(jti)) {
            log.warn("Refresh token jti={} is on the Redis blacklist", jti);
            throw new AppException(ErrorCode.TOKEN_INVALID);
        }

        String storedUserId = consumeRefreshTokenOwner(jti);
        if (storedUserId == null || !storedUserId.equals(userId.toString())) {
            log.warn("Refresh token jti={} is missing or already rotated in Redis", jti);
            throw new AppException(ErrorCode.TOKEN_INVALID);
        }

        Date expiration = claims.getExpiration();
        if (expiration != null) {
            blacklistToken(jti, expiration);
        }
        return claims;
    }

    private String consumeRefreshTokenOwner(String jti) {
        try {
            return redisTemplate.opsForValue().getAndDelete(REFRESH_KEY_PREFIX + jti);
        } catch (Exception ex) {
            log.error("Unable to consume refresh token in Redis for jti={}", jti, ex);
            throw new AppException(ErrorCode.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public void revokeRefreshToken(String refreshToken) {
        Claims claims = parseSignedClaims(refreshToken, true);
        if (!TOKEN_TYPE_REFRESH.equalsIgnoreCase(claims.get(TOKEN_TYPE_CLAIM, String.class))) {
            throw new AppException(ErrorCode.TOKEN_INVALID);
        }

        String jti = claims.getId();
        if (jti == null || jti.isBlank()) {
            throw new AppException(ErrorCode.TOKEN_INVALID);
        }

        try {
            redisTemplate.delete(REFRESH_KEY_PREFIX + jti);
        } catch (Exception ex) {
            log.error("Unable to delete refresh token from Redis for jti={}", jti, ex);
            throw new AppException(ErrorCode.INTERNAL_SERVER_ERROR);
        }

        Date expiration = claims.getExpiration();
        if (expiration != null) {
            blacklistToken(jti, expiration);
        }
    }

    private Claims parseSignedClaims(String token, boolean allowExpired) {
        if (token == null || token.isBlank()) {
            throw new AppException(ErrorCode.TOKEN_INVALID);
        }

        String cleanToken = token.trim();
        if (cleanToken.regionMatches(true, 0, "Bearer ", 0, 7)) {
            cleanToken = cleanToken.substring(7).trim();
        }
        if (cleanToken.isBlank()) {
            throw new AppException(ErrorCode.TOKEN_INVALID);
        }

        try {
            return Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(cleanToken)
                    .getPayload();
        } catch (ExpiredJwtException ex) {
            if (allowExpired && ex.getClaims() != null) {
                return ex.getClaims();
            }
            log.warn("JWT token has expired: {}", ex.getMessage());
            throw new AppException(ErrorCode.TOKEN_EXPIRED);
        } catch (AppException ex) {
            throw ex;
        } catch (JwtException | IllegalArgumentException ex) {
            log.warn("JWT token is invalid (signature or structure): {}", ex.getMessage());
            throw new AppException(ErrorCode.TOKEN_INVALID);
        }
    }

    private String getRefreshTokenOwner(String jti) {
        try {
            return redisTemplate.opsForValue().get(REFRESH_KEY_PREFIX + jti);
        } catch (Exception ex) {
            log.error("Unable to verify refresh token in Redis for jti={}", jti, ex);
            throw new AppException(ErrorCode.INTERNAL_SERVER_ERROR);
        }
    }

    private boolean isTokenBlacklisted(String jti) {
        if (jti == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(BLACKLIST_KEY_PREFIX + jti));
        } catch (Exception ex) {
            log.error("Unable to check the token blacklist in Redis", ex);
            throw new AppException(ErrorCode.INTERNAL_SERVER_ERROR);
        }
    }

    private void validateTokenVersion(Claims claims) {
        Long userId = getUserId(claims);
        if (userId == null) {
            throw new AppException(ErrorCode.TOKEN_INVALID);
        }

        Object versionClaim = claims.get("tokenVersion");
        long tokenVersion = versionClaim instanceof Number number ? number.longValue() : 0L;

        if (tokenVersion < getTokenVersion(userId)) {
            throw new AppException(ErrorCode.TOKEN_INVALID);
        }
    }

    private long getTokenVersion(Long userId) {
        if (userId == null) {
            return 0L;
        }
        try {
            String versionStr = redisTemplate.opsForValue().get(USER_VERSION_KEY_PREFIX + userId);
            return versionStr != null ? Long.parseLong(versionStr) : 0L;
        } catch (Exception ex) {
            log.error("Unable to retrieve the token version from Redis for userId={}", userId, ex);
            throw new AppException(ErrorCode.INTERNAL_SERVER_ERROR);
        }
    }

    private void blacklistToken(String jti, Date expiration) {
        Duration ttl = Duration.between(Instant.now(), expiration.toInstant());
        if (ttl.isPositive()) {
            try {
                redisTemplate.opsForValue().set(BLACKLIST_KEY_PREFIX + jti, "1", ttl);
            } catch (Exception ex) {
                log.error("Unable to add the token to the Redis blacklist", ex);
                throw new AppException(ErrorCode.INTERNAL_SERVER_ERROR);
            }
        }
    }

    private Long getUserId(Claims claims) {
        if (claims == null) {
            return null;
        }
        String subject = claims.getSubject();
        if (subject == null || subject.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(subject);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
