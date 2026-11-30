package com.example.drmayday.features.admin.dto;

import com.example.drmayday.entity.Employee;
import com.fasterxml.jackson.annotation.JsonProperty;

public record UpdatedAdminStaffResponse(
        @JsonProperty("person_id") Long personId,
        @JsonProperty("branch_id") Long branchId,
        @JsonProperty("branch_name") String branchName) {

    public static UpdatedAdminStaffResponse from(Employee employee) {
        return new UpdatedAdminStaffResponse(employee.getEmployeeId(), employee.getBranchId(),
                employee.getBranch() == null ? null : employee.getBranch().getName());
    }
}
