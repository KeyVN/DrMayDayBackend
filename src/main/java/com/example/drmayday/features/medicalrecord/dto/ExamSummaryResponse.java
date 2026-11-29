package com.example.drmayday.features.medicalrecord.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ExamSummaryResponse {
    @JsonProperty("exam_id") private Long examId;
    @JsonProperty("record_id") private Long recordId;
    @JsonProperty("record_type") private String recordType;
    @JsonProperty("doctor") private ExamDoctorResponse doctor;
    @JsonProperty("clinic") private ExamClinicResponse clinic;
    @JsonProperty("visit_number") private Integer visitNumber;
    @JsonProperty("exam_date") private LocalDate examDate;
    @JsonProperty("exam_session_type") private String examSessionType;
    @JsonProperty("serum_sample_collected") private Boolean serumSampleCollected;
    @JsonProperty("has_fever") private Boolean hasFever;
    @JsonProperty("fever_temperature_c") private BigDecimal feverTemperatureC;
    @JsonProperty("follow_up_date") private LocalDate followUpDate;
    @JsonProperty("visit_summary") private String visitSummary;
}
