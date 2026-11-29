package com.example.drmayday.features.topology.dto;

import com.example.drmayday.entity.ClinicRoom;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Response DTO for topology clinic APIs.
 */
public class ClinicResponse {

    @JsonProperty("clinic_id")
    private Long clinicId;

    @JsonProperty("branch_id")
    private Long branchId;

    @JsonProperty("clinic_name")
    private String clinicName;

    public ClinicResponse() {
    }

    public ClinicResponse(Long clinicId, Long branchId, String clinicName) {
        this.clinicId = clinicId;
        this.branchId = branchId;
        this.clinicName = clinicName;
    }

    public static ClinicResponse from(ClinicRoom room) {
        return new ClinicResponse(room.getClinicRoomId(), room.getBranchId(), room.getName());
    }

    public Long getClinicId() {
        return clinicId;
    }

    public Long getBranchId() {
        return branchId;
    }

    public String getClinicName() {
        return clinicName;
    }
}
