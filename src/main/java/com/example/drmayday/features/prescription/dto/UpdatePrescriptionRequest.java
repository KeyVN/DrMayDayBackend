package com.example.drmayday.features.prescription.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonSetter;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** Only supplied fields are updated; supplied items replace the existing list. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties({"treatmentNotesProvided", "stopMedicationSummaryProvided"})
public class UpdatePrescriptionRequest {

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

    @JsonIgnore
    private Boolean treatmentNotesProvided;

    @JsonIgnore
    private Boolean stopMedicationSummaryProvided;

    @JsonSetter("treatment_notes")
    public void setGhiChuDieuTri(String ghiChuDieuTri) {
        this.ghiChuDieuTri = ghiChuDieuTri;
        this.treatmentNotesProvided = true;
    }

    @JsonSetter("medications_to_stop_before_follow_up")
    public void setThuocCanNgungTruocTaiKham(String thuocCanNgungTruocTaiKham) {
        this.thuocCanNgungTruocTaiKham = thuocCanNgungTruocTaiKham;
        this.stopMedicationSummaryProvided = true;
    }
}
