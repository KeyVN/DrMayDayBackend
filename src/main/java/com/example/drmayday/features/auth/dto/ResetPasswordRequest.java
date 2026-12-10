package com.example.drmayday.features.auth.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ResetPasswordRequest(
        @Pattern(regexp = "^(?:\\s*|0[0-9]{9})$", message = "2004")
        @JsonProperty("phone_number")
        @JsonAlias("phone")
        String phoneNumber,

        @Pattern(regexp = AuthValidation.OPTIONAL_EMAIL_REGEX, message = "2003")
        @JsonProperty("email")
        String email,

        @NotBlank(message = "2001")
        @JsonProperty("reset_token")
        @JsonAlias("otp")
        String resetToken,

        @NotBlank(message = "2001")
        @JsonProperty("new_password")
        String newPassword,

        @NotBlank(message = "2001")
        @JsonProperty("confirm_password")
        String confirmPassword
) {
    public ResetPasswordRequest(String phoneNumber, String resetToken, String newPassword, String confirmPassword) {
        this(phoneNumber, null, resetToken, newPassword, confirmPassword);
    }

    @AssertTrue(message = "2001")
    @JsonIgnore
    public boolean isIdentifierPresent() {
        return (phoneNumber != null && !phoneNumber.isBlank())
                || (email != null && !email.isBlank());
    }
}
