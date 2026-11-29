package com.example.drmayday.features.rbac.dto;

import com.example.drmayday.entity.Permission;
import com.fasterxml.jackson.annotation.JsonProperty;

public record RolePermissionSummaryResponse(
        @JsonProperty("permission_id") Long permissionId,
        @JsonProperty("permission_name") String permissionName,
        @JsonProperty("permission_group") String permissionGroup,
        @JsonProperty("description") String description) {

    public static RolePermissionSummaryResponse fromEntity(Permission permission) {
        return new RolePermissionSummaryResponse(
                permission.getPermissionId(),
                permission.getName(),
                permission.getPermissionGroup(),
                permission.getDescription());
    }
}
