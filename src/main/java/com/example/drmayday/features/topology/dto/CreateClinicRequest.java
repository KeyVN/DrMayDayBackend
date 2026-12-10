package com.example.drmayday.features.topology.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request DTO for TOPOLOGY_CREATE_CLINIC.
 */
public class CreateClinicRequest {

    @NotBlank(message = "2001")
    @Size(max = 150, message = "2003")
    @JsonProperty("clinic_name")
    private String clinicName;

    @JsonProperty("department_id")
    private Long departmentId;

    public CreateClinicRequest() {
    }

    public String getClinicName() {
        return clinicName;
    }

    public void setClinicName(String clinicName) {
        this.clinicName = clinicName;
    }

    public Long getDepartmentId() {
        return departmentId;
    }

    public void setDepartmentId(Long departmentId) {
        this.departmentId = departmentId;
    }
}
