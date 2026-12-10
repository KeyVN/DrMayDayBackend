package com.example.drmayday.features.prescription.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

/** Required fields are checked in the service so each error carries a specific message. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreatePrescriptionRequest {

    @JsonProperty("record_id")
    private Long recordId;

    @JsonProperty("medical_record_id")
    private String medicalRecordId;

    @JsonProperty("phien_kham_id")
    @JsonAlias("exam_id")
    private Long phienKhamId;

    /** Defaults to today when omitted. */
    @JsonProperty("ngay_ke_don")
    @JsonAlias("prescribed_date")
    private LocalDate ngayKeDon;

    /** Defaults to DANG_DIEU_TRI when omitted. */
    @JsonProperty("trang_thai_don")
    @JsonAlias("prescription_status")
    private String trangThaiDon;

    @JsonProperty("ghi_chu_dieu_tri")
    @JsonAlias("treatment_notes")
    private String ghiChuDieuTri;

    @JsonProperty("note")
    private String note;

    @JsonProperty("items")
    private List<PrescriptionItemRequest> items;
}
