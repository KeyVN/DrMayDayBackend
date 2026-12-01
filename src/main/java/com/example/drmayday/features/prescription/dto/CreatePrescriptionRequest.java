package com.example.drmayday.features.prescription.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonAlias;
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

    /** Defaults to today when omitted. */
    @JsonProperty("prescribed_date")
    @JsonAlias("ngay_ke_don")
    private LocalDate ngayKeDon;

    /** Defaults to DANG_DIEU_TRI when omitted. */
    @JsonProperty("prescription_status")
    @JsonAlias("trang_thai_don")
    private String trangThaiDon;

    @JsonProperty("treatment_notes")
    @JsonAlias("ghi_chu_dieu_tri")
    private String ghiChuDieuTri;

    @JsonProperty("stop_medication_next_time")
    @JsonAlias("ngung_thuoc_lan_sau")
    private Boolean ngungThuocLanSau;

    @JsonProperty("medications_to_stop_before_follow_up")
    @JsonAlias("thuoc_can_ngung_truoc_tai_kham")
    private String thuocCanNgungTruocTaiKham;

    @JsonProperty("items")
    private List<PrescriptionItemRequest> items;
}
