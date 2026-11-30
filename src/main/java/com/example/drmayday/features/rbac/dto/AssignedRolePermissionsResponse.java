package com.example.drmayday.features.rbac.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.OffsetDateTime;
import java.util.List;

public record AssignedRolePermissionsResponse(
        @JsonProperty("role_id") Long roleId,
        @JsonProperty("permission_ids") List<Long> permissionIds,
        @JsonProperty("assigned_at") OffsetDateTime assignedAt) {
}
