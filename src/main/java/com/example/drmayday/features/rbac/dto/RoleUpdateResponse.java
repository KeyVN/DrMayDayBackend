package com.example.drmayday.features.rbac.dto;

import com.example.drmayday.entity.Role;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.OffsetDateTime;

public record RoleUpdateResponse(
        @JsonProperty("role_id") Long roleId,
        @JsonProperty("role_name") String roleName,
        @JsonProperty("display_name") String displayName,
        @JsonProperty("role_description") String roleDescription,
        @JsonProperty("updated_at") OffsetDateTime updatedAt) {

    public static RoleUpdateResponse fromEntity(Role role) {
        return new RoleUpdateResponse(
                role.getRoleId(),
                role.getName(),
                role.getDisplayName(),
                role.getDescription(),
                role.getUpdatedAt());
    }
}
