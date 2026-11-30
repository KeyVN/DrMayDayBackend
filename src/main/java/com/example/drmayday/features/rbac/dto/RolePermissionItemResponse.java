package com.example.drmayday.features.rbac.dto;

import com.example.drmayday.entity.RolePermission;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.OffsetDateTime;

public record RolePermissionItemResponse(
        @JsonProperty("permission_id") Long permissionId,
        @JsonProperty("permission_name") String permissionName,
        @JsonProperty("permission_group") String permissionGroup,
        @JsonProperty("description") String description,
        @JsonProperty("assigned_at") OffsetDateTime assignedAt,
        @JsonProperty("assigned_by_person_id") Long assignedByPersonId) {

    public static RolePermissionItemResponse fromEntity(RolePermission rolePermission) {
        return new RolePermissionItemResponse(
                rolePermission.getPermission().getPermissionId(),
                rolePermission.getPermission().getName(),
                rolePermission.getPermission().getPermissionGroup(),
                rolePermission.getPermission().getDescription(),
                rolePermission.getAssignedAt(),
                rolePermission.getAssignedByPersonId());
    }
}
