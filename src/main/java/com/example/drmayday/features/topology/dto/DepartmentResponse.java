package com.example.drmayday.features.topology.dto;

import com.example.drmayday.entity.Department;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.OffsetDateTime;

/**
 * Response DTO for topology department APIs.
 */
public class DepartmentResponse {

    @JsonProperty("department_id")
    private Long departmentId;

    @JsonProperty("branch_id")
    private Long branchId;

    @JsonProperty("name")
    private String name;

    @JsonProperty("description")
    private String description;

    @JsonProperty("active")
    private Boolean active;

    @JsonProperty("created_at")
    private OffsetDateTime createdAt;

    @JsonProperty("updated_at")
    private OffsetDateTime updatedAt;

    public DepartmentResponse() {
    }

    public DepartmentResponse(
            Long departmentId,
            Long branchId,
            String name,
            String description,
            Boolean active,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt) {
        this.departmentId = departmentId;
        this.branchId = branchId;
        this.name = name;
        this.description = description;
        this.active = active;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static DepartmentResponse from(Department department) {
        return new DepartmentResponse(
                department.getDepartmentId(),
                department.getBranchId(),
                department.getName(),
                department.getDescription(),
                department.getActive(),
                department.getCreatedAt(),
                department.getUpdatedAt());
    }

    public Long getDepartmentId() {
        return departmentId;
    }

    public Long getBranchId() {
        return branchId;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public Boolean getActive() {
        return active;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
