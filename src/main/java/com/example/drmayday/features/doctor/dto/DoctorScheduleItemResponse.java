package com.example.drmayday.features.doctor.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDate;

public record DoctorScheduleItemResponse(
        @JsonProperty("id") String id,
        @JsonProperty("medical_record_id") String medicalRecordId,
        @JsonProperty("exam_id") String examId,
        @JsonProperty("patient_id") String patientId,
        @JsonProperty("patient_name") String patientName,
        @JsonProperty("visit_type") String visitType,
        @JsonProperty("visit_number") Integer visitNumber,
        @JsonProperty("scheduled_date") LocalDate scheduledDate,
        @JsonProperty("scheduled_time") String scheduledTime,
        @JsonProperty("status") String status,
        @JsonProperty("diagnosis_summary") String diagnosisSummary,
        @JsonProperty("record_type") String recordType
) {
}
