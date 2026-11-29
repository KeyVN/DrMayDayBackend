package com.example.drmayday.features.rbac.dto;

import com.example.drmayday.entity.Role;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.OffsetDateTime;
import java.util.List;

public record RoleDetailResponse(
        @JsonProperty("role_id") Long roleId,
        @JsonProperty("role_name") String roleName,
        @JsonProperty("display_name") String displayName,
        @JsonProperty("role_description") String roleDescription,
        @JsonProperty("created_at") OffsetDateTime createdAt,
        @JsonProperty("updated_at") OffsetDateTime updatedAt,
        @JsonProperty("permissions") List<RolePermissionSummaryResponse> permissions) {

    public static RoleDetailResponse fromEntity(Role role, List<RolePermissionSummaryResponse> permissions) {
        return new RoleDetailResponse(
                role.getRoleId(),
                role.getName(),
                role.getDisplayName(),
                role.getDescription(),
                role.getCreatedAt(),
                role.getUpdatedAt(),
                permissions);
    }
}
