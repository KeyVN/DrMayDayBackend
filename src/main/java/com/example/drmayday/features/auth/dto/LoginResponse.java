package com.example.drmayday.features.auth.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record LoginResponse(
        @JsonProperty("access_token") String accessToken,
        @JsonProperty("refresh_token") String refreshToken,
        @JsonProperty("token_type") String tokenType,
        @JsonProperty("expires_in") long expiresIn,
        @JsonProperty("refresh_expires_in") Long refreshExpiresIn,
        UserInfo user
) {
    public LoginResponse(String accessToken, String tokenType, long expiresIn, UserInfo user) {
        this(accessToken, null, tokenType, expiresIn, null, user);
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record UserInfo(
            @JsonProperty("user_id") Long userId,
            @JsonProperty("person_id") Long personId,
            String username,
            @JsonProperty("full_name") String fullName,
            @JsonProperty("phone_number") String phoneNumber,
            @JsonProperty("email") String email,
            @JsonProperty("role_id") Long roleId,
            @JsonProperty("role_name") String roleName,
            @JsonProperty("is_active") Boolean active
    ) {
        public UserInfo(
                Long userId,
                Long personId,
                String username,
                String fullName,
                String phoneNumber,
                Long roleId,
                String roleName,
                Boolean active
        ) {
            this(userId, personId, username, fullName, phoneNumber, null, roleId, roleName, active);
        }
    }
}
