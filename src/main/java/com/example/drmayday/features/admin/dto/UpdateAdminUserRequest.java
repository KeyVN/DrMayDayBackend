package com.example.drmayday.features.admin.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateAdminUserRequest(
        @JsonProperty("username")
        @Pattern(regexp = ".*\\S.*", message = "2003")
        @Size(max = 100, message = "2003")
        String username,
        @JsonProperty("is_active")
        Boolean isActive) {
    public boolean hasUpdates() {
        return username != null || isActive != null;
    }

    @AssertTrue(message = "2001")
    public boolean isValidUpdate() {
        return hasUpdates();
    }
}
