package com.example.drmayday.features.auth.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ForgotPasswordRequest(
        @NotBlank(message = "2001")
        @Pattern(regexp = "^0[0-9]{9}$", message = "2004")
        @JsonProperty("phone_number")
        @JsonAlias("phone")
        String phoneNumber
) {
}
