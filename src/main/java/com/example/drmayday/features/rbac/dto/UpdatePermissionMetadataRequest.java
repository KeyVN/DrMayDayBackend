package com.example.drmayday.features.rbac.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSetter;

import java.util.LinkedHashSet;
import java.util.Set;

public class UpdatePermissionMetadataRequest {

    private String permissionGroup;
    private String description;
    private boolean permissionGroupProvided;
    private boolean descriptionProvided;

    @JsonIgnore
    private final Set<String> unsupportedFields = new LinkedHashSet<>();

    @JsonProperty("permission_group")
    public String getPermissionGroup() {
        return permissionGroup;
    }

    @JsonSetter("permission_group")
    @JsonAlias({"group_name", "groupName", "nhom_quyen", "nhomQuyen"})
    public void setPermissionGroup(String permissionGroup) {
        this.permissionGroup = permissionGroup;
        this.permissionGroupProvided = true;
    }

    @JsonProperty("description")
    public String getDescription() {
        return description;
    }

    @JsonSetter("description")
    @JsonAlias({"mo_ta", "moTa"})
    public void setDescription(String description) {
        this.description = description;
        this.descriptionProvided = true;
    }

    @JsonAnySetter
    public void addUnsupportedField(String name, Object value) {
        unsupportedFields.add(name);
    }

    @JsonIgnore
    public Set<String> getUnsupportedFields() {
        return Set.copyOf(unsupportedFields);
    }

    public boolean hasPermissionGroup() {
        return permissionGroupProvided;
    }

    public boolean hasDescription() {
        return descriptionProvided;
    }

    public boolean hasUpdates() {
        return permissionGroupProvided || descriptionProvided;
    }
}
