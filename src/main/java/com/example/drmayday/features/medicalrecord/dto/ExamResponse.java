package com.example.drmayday.features.medicalrecord.dto;

import com.example.drmayday.entity.MedicalVisit;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ExamResponse {
    @JsonProperty("exam_id") private Long examId;
    @JsonProperty("record_id") private Long recordId;
    @JsonProperty("doctor_id") private Long doctorId;
    @JsonProperty("clinic_id") private Long clinicId;
    @JsonProperty("record_type") private String recordType;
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
    @JsonProperty("doctor") private ExamDoctorResponse doctor;
    @JsonProperty("clinic") private ExamClinicResponse clinic;

    public static ExamResponse from(MedicalVisit visit) {
        return ExamResponse.builder()
                .examId(visit.getMedicalVisitId())
                .recordId(visit.getMedicalRecordId())
                .doctorId(visit.getPhysicianId())
                .clinicId(visit.getClinicRoomId())
                .recordType(visit.getMedicalRecordType())
                .examDate(visit.getVisitDate())
                .visitNumber(visit.getVisitNumber())
                .examSessionType(visit.getVisitType())
                .serumSampleCollected(visit.getSerumSampleStored())
                .hasFever(visit.getFever())
                .feverTemperatureC(visit.getFeverTemperatureCelsius())
                .followUpDate(visit.getFollowUpDate())
                .visitSummary(visit.getVisitSummary())
                .nextVisitPlan(visit.getNextVisitManagement())
                .instructions(visit.getInstructions())
                .build();
    }

    public static ExamResponse summary(MedicalVisit visit, String doctorName, String clinicName) {
        ExamResponse response = from(visit);
        response.doctor = ExamDoctorResponse.builder()
                .doctorId(visit.getPhysicianId())
                .doctorName(doctorName)
                .build();
        if (visit.getClinicRoomId() != null) {
            response.clinic = ExamClinicResponse.builder()
                    .clinicId(visit.getClinicRoomId())
                    .clinicName(clinicName)
                    .build();
        }
        return response;
    }
}
