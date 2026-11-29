package com.example.drmayday.features.medicalrecord.dto;

import com.example.drmayday.entity.MedicalRecord;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class MedicalRecordResponse {
    @JsonProperty("record_id") private Long recordId;
    @JsonProperty("patient_id") private Long patientId;
    @JsonProperty("record_type") private String loaiBenhAn;
    @JsonProperty("status") private String trangThai;
    @JsonProperty("referral_diagnosis") private String chanDoanTuyenTruoc;
    @JsonProperty("initial_clinic_diagnosis") private String chanDoanBanDauPhongKham;
    @JsonProperty("onset_duration_weeks") private BigDecimal thoiGianKhoiPhatTuan;
    @JsonProperty("first_examination_at") private String thoiDiemKhamLanDau;
    @JsonProperty("outpatient_treatment_start_date") private String ngayBatDauDieuTriNgoaiTru;
    @JsonProperty("outpatient_treatment_end_date") private String ngayKetThucDieuTriNgoaiTru;
    @JsonProperty("insurance_treatment_outcome") private String ketQuaDieuTriBaoHiem;
    @JsonProperty("family_history") private String tienSuGiaDinh;
    @JsonProperty("family_history_details") private String tienSuGiaDinhGhiRo;
    @JsonProperty("treated_before_first_visit") private Boolean daDieuTriTruocKham;
    @JsonProperty("full_name") private String hoTen;

    public static MedicalRecordResponse from(MedicalRecord r) {
        return MedicalRecordResponse.builder()
                .recordId(r.getMedicalRecordId())
                .patientId(r.getPatientId())
                .loaiBenhAn(r.getMedicalRecordType())
                .trangThai(r.getStatus())
                .chanDoanTuyenTruoc(r.getReferringFacilityDiagnosis())
                .chanDoanBanDauPhongKham(r.getInitialClinicDiagnosis())
                .thoiGianKhoiPhatTuan(r.getOnsetDurationWeeks())
                .thoiDiemKhamLanDau(r.getFirstVisitAt() != null ? r.getFirstVisitAt().toString() : null)
                .ngayBatDauDieuTriNgoaiTru(r.getOutpatientTreatmentStartDate() != null ? r.getOutpatientTreatmentStartDate().toString() : null)
                .ngayKetThucDieuTriNgoaiTru(r.getOutpatientTreatmentEndDate() != null ? r.getOutpatientTreatmentEndDate().toString() : null)
                .ketQuaDieuTriBaoHiem(r.getInsuranceTreatmentOutcome())
                .tienSuGiaDinh(r.getFamilyHistory())
                .tienSuGiaDinhGhiRo(r.getFamilyHistoryDescription())
                .daDieuTriTruocKham(r.getTreatedBeforeVisit())
                .build();
    }

    public static MedicalRecordResponse fromWithName(MedicalRecord r, String hoTen) {
        MedicalRecordResponse resp = from(r);
        resp.setHoTen(hoTen);
        return resp;
    }
}
