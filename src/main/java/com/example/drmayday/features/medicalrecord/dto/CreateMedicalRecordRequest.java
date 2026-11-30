package com.example.drmayday.features.medicalrecord.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class CreateMedicalRecordRequest {
    @JsonProperty("patient_id")
    private Long patientId;

    @NotBlank(message = "2001")
    @JsonProperty("loai_benh_an")
    @JsonAlias("record_type")
    private String loaiBenhAn;

    @JsonProperty("trang_thai")
    @JsonAlias("status")
    private String trangThai;

    @JsonProperty("chan_doan_tuyen_truoc")
    @JsonAlias("referral_diagnosis")
    private String chanDoanTuyenTruoc;

    @JsonProperty("chan_doan_ban_dau_phong_kham")
    @JsonAlias("initial_clinic_diagnosis")
    private String chanDoanBanDauPhongKham;

    @JsonProperty("thoi_gian_khoi_phat_tuan")
    @JsonAlias("onset_duration_weeks")
    private BigDecimal thoiGianKhoiPhatTuan;

    @JsonProperty("thoi_diem_kham_lan_dau")
    @JsonAlias("first_examination_at")
    private String thoiDiemKhamLanDau;

    @JsonProperty("ngay_bat_dau_dieu_tri_ngoai_tru")
    @JsonAlias("outpatient_treatment_start_date")
    private String ngayBatDauDieuTriNgoaiTru;

    @JsonProperty("ngay_ket_thuc_dieu_tri_ngoai_tru")
    @JsonAlias("outpatient_treatment_end_date")
    private String ngayKetThucDieuTriNgoaiTru;

    @JsonProperty("ket_qua_dieu_tri_bao_hiem")
    @JsonAlias("insurance_treatment_outcome")
    private String ketQuaDieuTriBaoHiem;

    @JsonProperty("tien_su_gia_dinh")
    @JsonAlias("family_history")
    private String tienSuGiaDinh;

    @JsonProperty("tien_su_gia_dinh_ghi_ro")
    @JsonAlias("family_history_details")
    private String tienSuGiaDinhGhiRo;

    @JsonProperty("da_dieu_tri_truoc_kham")
    @JsonAlias("treated_before_first_visit")
    private Boolean daDieuTriTruocKham;
}
