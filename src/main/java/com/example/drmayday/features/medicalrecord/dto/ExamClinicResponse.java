package com.example.drmayday.features.medicalrecord.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ExamClinicResponse {
    @JsonProperty("clinic_id") private Long clinicId;
    @JsonProperty("clinic_name") private String clinicName;
}
