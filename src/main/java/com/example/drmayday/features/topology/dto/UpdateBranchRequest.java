package com.example.drmayday.features.topology.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request DTO for TOPOLOGY_UPDATE_BRANCH. Omitted fields remain unchanged.
 */
public class UpdateBranchRequest {

    @Size(max = 150, message = "2003")
    @JsonProperty("branch_name")
    private String branchName;

    @Size(max = 500, message = "2003")
    @JsonProperty("address")
    private String address;

    // An empty phone value means the phone number should be removed.
    @Pattern(regexp = "^\\s*(\\+?[0-9]{8,15})?\\s*$", message = "2004")
    @JsonProperty("phone_number")
    private String phoneNumber;

    private boolean phoneNumberProvided;

    @JsonProperty("is_active")
    private Boolean active;

    public UpdateBranchRequest() {
    }

    public String getBranchName() {
        return branchName;
    }

    public void setBranchName(String branchName) {
        this.branchName = branchName;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public void setPhoneNumber(String phoneNumber) {
        this.phoneNumber = phoneNumber;
        this.phoneNumberProvided = true;
    }

    public boolean isPhoneNumberProvided() {
        return phoneNumberProvided;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }
}
