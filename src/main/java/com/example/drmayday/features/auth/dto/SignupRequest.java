package com.example.drmayday.features.auth.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request payload for public patient account registration ({@code POST /api/v1/auth/signup}).
 */
public record SignupRequest(
        @NotBlank(message = "2001")
        @Pattern(regexp = "^(?:\\s*|0[0-9]{9})$", message = "2004")
        @JsonProperty("phone")
        String phone,

        @JsonProperty("email")
        String email,

        @NotBlank(message = "2001")
        @JsonProperty("password")
        String password,

        @JsonProperty("confirm_password")
        String confirmPassword,

        @NotBlank(message = "2001")
        @Size(max = 150, message = "2003")
        @JsonProperty("full_name")
        String fullName,

        @JsonProperty("role")
        String role
) {
}
