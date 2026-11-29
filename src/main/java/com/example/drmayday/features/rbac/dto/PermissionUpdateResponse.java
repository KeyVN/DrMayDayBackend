package com.example.drmayday.features.rbac.dto;

import com.example.drmayday.entity.Permission;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.OffsetDateTime;

public record PermissionUpdateResponse(
        @JsonProperty("permission_id") Long permissionId,
        @JsonProperty("permission_name") String permissionName,
        @JsonProperty("permission_group") String permissionGroup,
        @JsonProperty("description") String description,
        @JsonProperty("updated_at") OffsetDateTime updatedAt) {

    public static PermissionUpdateResponse fromEntity(Permission permission) {
        return new PermissionUpdateResponse(
                permission.getPermissionId(),
                permission.getName(),
                permission.getPermissionGroup(),
                permission.getDescription(),
                permission.getUpdatedAt());
    }
}
