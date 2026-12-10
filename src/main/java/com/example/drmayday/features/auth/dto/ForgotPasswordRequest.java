package com.example.drmayday.features.auth.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Pattern;

public record ForgotPasswordRequest(
        @Pattern(regexp = "^(?:\\s*|0[0-9]{9})$", message = "2004")
        @JsonProperty("phone_number")
        @JsonAlias("phone")
        String phoneNumber,

        @Pattern(regexp = AuthValidation.OPTIONAL_EMAIL_REGEX, message = "2003")
        @JsonProperty("email")
        String email
) {
    public ForgotPasswordRequest(String phoneNumber) {
        this(phoneNumber, null);
    }

    @AssertTrue(message = "2001")
    @JsonIgnore
    public boolean isIdentifierPresent() {
        return (phoneNumber != null && !phoneNumber.isBlank())
                || (email != null && !email.isBlank());
    }
}
