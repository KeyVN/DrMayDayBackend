package com.example.drmayday.features.medicalrecord.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ExamDoctorResponse {
    @JsonProperty("doctor_id") private Long doctorId;
    @JsonProperty("doctor_name") private String doctorName;
}
