package com.example.drmayday.features.medicalrecord.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class CreateExamRequest {
    @NotNull(message = "2001")
    @JsonProperty("record_id") private Long recordId;
    @JsonProperty("clinic_id") private Long clinicId;
    @JsonProperty("exam_date") private LocalDate examDate;
    @JsonProperty("visit_number") private Integer visitNumber;
    @JsonProperty("exam_session_type") private String examSessionType;
    @JsonProperty("serum_sample_collected") private Boolean serumSampleCollected;
    @JsonProperty("has_fever") private Boolean hasFever;
    @JsonProperty("fever_temperature_c") private BigDecimal feverTemperatureC;
    @JsonProperty("follow_up_date") private LocalDate followUpDate;
    @JsonProperty("visit_summary") private String visitSummary;
    @JsonProperty("next_visit_plan") private String nextVisitPlan;
    @JsonProperty("instructions") private String instructions;
}
