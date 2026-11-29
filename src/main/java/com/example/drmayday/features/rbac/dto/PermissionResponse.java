package com.example.drmayday.features.rbac.dto;

import com.example.drmayday.entity.Permission;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PermissionResponse {

    @JsonProperty("permission_id")
    @JsonAlias({"permissionId", "ma_quyen_han", "maQuyenHan"})
    private Long permissionId;

    @JsonProperty("permission_name")
    @JsonAlias({"permissionName", "ten_quyen_han", "tenQuyenHan", "name"})
    private String permissionName;

    @JsonProperty("description")
    @JsonAlias({"mo_ta", "moTa"})
    private String description;

    @JsonProperty("permission_group")
    @JsonAlias({"groupName", "nhom_quyen", "nhomQuyen", "permissionGroup"})
    private String permissionGroup;

    @JsonProperty("created_at")
    private OffsetDateTime createdAt;

    @JsonProperty("updated_at")
    private OffsetDateTime updatedAt;

    public static PermissionResponse fromEntity(Permission permission) {
        if (permission == null) {
            return null;
        }
        return PermissionResponse.builder()
                .permissionId(permission.getPermissionId())
                .permissionName(permission.getName())
                .description(permission.getDescription())
                .permissionGroup(permission.getPermissionGroup())
                .createdAt(permission.getCreatedAt())
                .updatedAt(permission.getUpdatedAt())
                .build();
    }
}
