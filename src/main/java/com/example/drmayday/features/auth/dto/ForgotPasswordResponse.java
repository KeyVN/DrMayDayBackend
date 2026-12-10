package com.example.drmayday.features.auth.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ForgotPasswordResponse(
        @JsonProperty("dev_otp") String devOtp
) {
}
