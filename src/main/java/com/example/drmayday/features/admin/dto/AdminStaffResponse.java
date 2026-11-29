package com.example.drmayday.features.admin.dto;

import com.example.drmayday.entity.Employee;
import com.fasterxml.jackson.annotation.JsonProperty;

public record AdminStaffResponse(
        @JsonProperty("person_id") Long personId,
        @JsonProperty("full_name") String fullName,
        @JsonProperty("phone_number") String phoneNumber,
        @JsonProperty("branch_id") Long branchId,
        @JsonProperty("branch_name") String branchName) {

    public static AdminStaffResponse from(Employee employee) {
        return new AdminStaffResponse(employee.getEmployeeId(), employee.getPerson().getFullName(),
                employee.getPerson().getPhoneNumber(), employee.getBranchId(),
                employee.getBranch() == null ? null : employee.getBranch().getName());
    }
}
