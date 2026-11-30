package com.example.drmayday.features.auth.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank(message = "2001")
        @JsonProperty("login_identifier")
        String loginIdentifier,

        @NotBlank(message = "2001")
        @JsonProperty("password")
        String password
) {
}
