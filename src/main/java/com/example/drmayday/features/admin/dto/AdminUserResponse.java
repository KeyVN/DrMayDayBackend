package com.example.drmayday.features.admin.dto;

import com.example.drmayday.entity.UserAccount;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.OffsetDateTime;

public record AdminUserResponse(
        @JsonProperty("user_id") Long userId,
        @JsonProperty("person_id") Long personId,
        @JsonProperty("username") String username,
        @JsonProperty("full_name") String fullName,
        @JsonProperty("phone_number") String phoneNumber,
        @JsonProperty("role_id") Long roleId,
        @JsonProperty("role_name") String roleName,
        @JsonProperty("is_active") Boolean isActive,
        @JsonProperty("created_at") OffsetDateTime createdAt,
        @JsonProperty("updated_at") OffsetDateTime updatedAt) {

    public static AdminUserResponse from(UserAccount account) {
        var person = account.getPerson();
        var role = account.getRole();
        return new AdminUserResponse(account.getAccountId(), person.getPersonId(), account.getUsername(),
                person.getFullName(), person.getPhoneNumber(), role.getRoleId(), role.getName(),
                account.getActive(), account.getCreatedAt(), account.getUpdatedAt());
    }
}
