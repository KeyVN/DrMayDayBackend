package com.example.drmayday.features.medicalrecord.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SlideMedicalRecordSummaryResponse {

    @JsonProperty("id")
    private String id;

    @JsonProperty("patient_id")
    private String patientId;

    @JsonProperty("patient_name")
    private String patientName;

    @JsonProperty("template_id")
    private String templateId;

    @JsonProperty("template_name")
    private String templateName;

    @JsonProperty("assigned_doctor_id")
    private String assignedDoctorId;

    @JsonProperty("assigned_doctor_name")
    private String assignedDoctorName;

    @JsonProperty("status")
    private String status;

    @JsonProperty("instructions")
    private String instructions;

    @JsonProperty("created_at")
    private OffsetDateTime createdAt;

    @JsonProperty("updated_at")
    private OffsetDateTime updatedAt;

    @JsonProperty("completed_at")
    private OffsetDateTime completedAt;
}
