package com.example.drmayday.features.topology.dto;

import com.example.drmayday.entity.Branch;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Branch response DTO for topology branch APIs.
 */
public class BranchResponse {

    @JsonProperty("branch_id")
    private Long branchId;

    @JsonProperty("branch_name")
    private String branchName;

    @JsonProperty("address")
    private String address;

    @JsonProperty("phone_number")
    private String phoneNumber;

    @JsonProperty("is_active")
    private Boolean active;

    public BranchResponse() {
    }

    public BranchResponse(Long branchId, String branchName, String address, String phoneNumber, Boolean active) {
        this.branchId = branchId;
        this.branchName = branchName;
        this.address = address;
        this.phoneNumber = phoneNumber;
        this.active = active;
    }

    public static BranchResponse from(Branch branch) {
        return new BranchResponse(
                branch.getBranchId(),
                branch.getName(),
                branch.getAddress(),
                branch.getPhoneNumber(),
                branch.getActive());
    }

    public Long getBranchId() {
        return branchId;
    }

    public String getBranchName() {
        return branchName;
    }

    public String getAddress() {
        return address;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public Boolean getActive() {
        return active;
    }
}
