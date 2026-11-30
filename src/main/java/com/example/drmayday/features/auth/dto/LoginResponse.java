package com.example.drmayday.features.auth.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record LoginResponse(
        @JsonProperty("access_token") String accessToken,
        @JsonProperty("token_type") String tokenType,
        @JsonProperty("expires_in") long expiresIn,
        UserInfo user
) {
    public record UserInfo(
            @JsonProperty("user_id") Long userId,
            @JsonProperty("person_id") Long personId,
            String username,
            @JsonProperty("full_name") String fullName,
            @JsonProperty("phone_number") String phoneNumber,
            @JsonProperty("role_id") Long roleId,
            @JsonProperty("role_name") String roleName,
            @JsonProperty("is_active") Boolean active
    ) {
    }
}
