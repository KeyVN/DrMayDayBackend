package com.example.drmayday.features.security;

import io.jsonwebtoken.Claims;

public interface JwtTokenProvider {

    String generateToken(Long userId, Long personId, String username, String phoneNumber, String roleName);

    String generateRefreshToken(Long userId, Long personId, String username, String phoneNumber, String roleName);

    long getAccessTokenExpirationSeconds();

    long getRefreshTokenExpirationSeconds();

    void invalidateToken(String token);

    void invalidateUserTokens(Long userId);

    Claims validateRefreshToken(String refreshToken);

    default Claims consumeRefreshToken(String refreshToken) {
        Claims claims = validateRefreshToken(refreshToken);
        revokeRefreshToken(refreshToken);
        return claims;
    }

    void revokeRefreshToken(String refreshToken);

    default String generateToken(Long userId, String phone, String roleName) {
        return generateToken(userId, userId, null, phone, roleName);
    }

    default String generateToken(Integer userId, String phone, String roleName) {
        Long resolvedUserId = userId != null ? userId.longValue() : null;
        return generateToken(resolvedUserId, resolvedUserId, null, phone, roleName);
    }

    Claims parseAndValidateClaims(String token);
}
