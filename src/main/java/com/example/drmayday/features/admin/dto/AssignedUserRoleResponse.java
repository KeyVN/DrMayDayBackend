package com.example.drmayday.features.admin.dto;

import com.example.drmayday.entity.UserAccount;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.OffsetDateTime;

public record AssignedUserRoleResponse(
        @JsonProperty("user_id") Long userId,
        @JsonProperty("person_id") Long personId,
        @JsonProperty("role_id") Long roleId,
        @JsonProperty("role_name") String roleName,
        @JsonProperty("updated_at") OffsetDateTime updatedAt) {

    public static AssignedUserRoleResponse from(UserAccount account) {
        return new AssignedUserRoleResponse(account.getAccountId(), account.getPerson().getPersonId(),
                account.getRole().getRoleId(), account.getRole().getName(), account.getUpdatedAt());
    }
}
