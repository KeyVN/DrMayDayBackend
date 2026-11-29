package com.example.drmayday.features.rbac.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record RolePermissionsResponse(
        @JsonProperty("role_id") Long roleId,
        @JsonProperty("permissions") List<RolePermissionItemResponse> permissions) {
}
