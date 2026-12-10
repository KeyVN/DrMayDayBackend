package com.example.drmayday.features.auth.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;

public record RefreshTokenRequest(
        @NotBlank(message = "2001")
        @JsonProperty("refresh_token")
        @JsonAlias("refreshToken")
        String refreshToken
) {
}
