package com.example.drmayday.features.medicalrecord.dto;

import com.example.drmayday.features.template.dto.TemplateResponse;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SlideMedicalRecordDetailResponse {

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

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonProperty("template")
    private TemplateResponse template;

    @JsonProperty("answers")
    @Builder.Default
    private List<SlideMedicalRecordAnswerResponse> answers = List.of();

    public static SlideMedicalRecordDetailResponse fromSummary(
            SlideMedicalRecordSummaryResponse summary,
            TemplateResponse template,
            List<SlideMedicalRecordAnswerResponse> answers) {
        return SlideMedicalRecordDetailResponse.builder()
                .id(summary.getId())
                .patientId(summary.getPatientId())
                .patientName(summary.getPatientName())
                .templateId(summary.getTemplateId())
                .templateName(summary.getTemplateName())
                .assignedDoctorId(summary.getAssignedDoctorId())
                .assignedDoctorName(summary.getAssignedDoctorName())
                .status(summary.getStatus())
                .instructions(summary.getInstructions())
                .createdAt(summary.getCreatedAt())
                .updatedAt(summary.getUpdatedAt())
                .completedAt(summary.getCompletedAt())
                .template(template)
                .answers(answers != null ? answers : List.of())
                .build();
    }
}
