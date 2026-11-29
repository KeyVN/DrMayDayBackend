package com.example.drmayday.features.admin.dto;

import com.example.drmayday.entity.UserAccount;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.OffsetDateTime;

public record AdminUserUpdateResponse(
        @JsonProperty("user_id") Long userId,
        @JsonProperty("person_id") Long personId,
        @JsonProperty("username") String username,
        @JsonProperty("role_id") Long roleId,
        @JsonProperty("is_active") Boolean isActive,
        @JsonProperty("updated_at") OffsetDateTime updatedAt) {

    public static AdminUserUpdateResponse from(UserAccount account) {
        return new AdminUserUpdateResponse(account.getAccountId(), account.getPerson().getPersonId(),
                account.getUsername(), account.getRole().getRoleId(), account.getActive(), account.getUpdatedAt());
    }
}
