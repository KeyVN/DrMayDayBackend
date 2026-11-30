package com.example.drmayday.features.rbac.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSetter;

public class UpdateRoleRequest {

    private String roleName;
    private String displayName;
    private String roleDescription;
    private boolean roleDescriptionProvided;

    @JsonProperty("role_name")
    public String getRoleName() {
        return roleName;
    }

    @JsonSetter("role_name")
    @JsonAlias({"roleName", "ten_vai_tro", "name"})
    public void setRoleName(String roleName) {
        this.roleName = roleName;
    }

    @JsonProperty("display_name")
    public String getDisplayName() {
        return displayName;
    }

    @JsonSetter("display_name")
    @JsonAlias({"displayName", "ten_hien_thi"})
    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    @JsonProperty("role_description")
    public String getRoleDescription() {
        return roleDescription;
    }

    @JsonSetter("role_description")
    @JsonAlias({"description", "mo_ta_vai_tro", "mo_ta"})
    public void setRoleDescription(String roleDescription) {
        this.roleDescription = roleDescription;
        this.roleDescriptionProvided = true;
    }

    public boolean hasRoleDescription() {
        return roleDescriptionProvided;
    }

    public boolean hasUpdates() {
        return roleName != null || displayName != null || roleDescriptionProvided;
    }
}
