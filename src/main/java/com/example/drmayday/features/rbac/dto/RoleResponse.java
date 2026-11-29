package com.example.drmayday.features.rbac.dto;

import com.example.drmayday.entity.Role;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoleResponse {

    @JsonProperty("role_id")
    @JsonAlias({"roleId", "ma_vai_tro"})
    private Long roleId;

    @JsonProperty("role_name")
    @JsonAlias({"roleName", "ten_vai_tro"})
    private String roleName;

    @JsonProperty("display_name")
    @JsonAlias({"displayName", "ten_hien_thi"})
    private String displayName;

    @JsonProperty("role_description")
    @JsonAlias({"description", "mo_ta_vai_tro", "mo_ta"})
    private String description;

    @JsonProperty("created_at")
    private OffsetDateTime createdAt;

    @JsonProperty("updated_at")
    private OffsetDateTime updatedAt;

    public static RoleResponse fromEntity(Role role) {
        if (role == null) {
            return null;
        }
        return RoleResponse.builder()
                .roleId(role.getRoleId())
                .roleName(role.getName())
                .displayName(role.getDisplayName())
                .description(role.getDescription())
                .createdAt(role.getCreatedAt())
                .updatedAt(role.getUpdatedAt())
                .build();
    }
}
