package com.example.drmayday.features.medicalrecord.dto;

import com.example.drmayday.entity.MedicalVisit;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ExamHistoryResponse {
    @JsonProperty("record_id") private Long recordId;
    @JsonProperty("record_type") private String loaiBenhAn;
    @JsonProperty("exam_id") private Long examId;
    @JsonProperty("visit_number") private Integer lanKhamThu;
    @JsonProperty("exam_date") private String ngayKham;
    @JsonProperty("doctor_id") private Long maBacSi;
    @JsonProperty("exam_session_type") private String loaiPhienKham;
    @JsonProperty("follow_up_date") private String ngayHenTaiKham;

    public static ExamHistoryResponse from(MedicalVisit v) {
        return ExamHistoryResponse.builder()
                .recordId(v.getMedicalRecordId())
                .loaiBenhAn(v.getMedicalRecordType())
                .examId(v.getMedicalVisitId())
                .lanKhamThu(v.getVisitNumber())
                .ngayKham(v.getVisitDate() != null ? v.getVisitDate().toString() : null)
                .maBacSi(v.getPhysicianId())
                .loaiPhienKham(v.getVisitType())
                .ngayHenTaiKham(v.getFollowUpDate() != null ? v.getFollowUpDate().toString() : null)
                .build();
    }
}
