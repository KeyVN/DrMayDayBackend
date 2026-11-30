package com.example.drmayday.features.medicalrecord.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class UpsertAcuteDiagnosisRequest {
    @NotNull(message = "2001")
    @JsonProperty("record_id")
    private Long recordId;

    @JsonProperty("nhap_vien") @JsonAlias("hospitalized") private Boolean nhapVien;
    @JsonProperty("cd_soc_phan_ve") @JsonAlias("diagnosed_anaphylactic_shock") private Boolean cdSocPhanVe;
    @JsonProperty("cd_phan_ve") @JsonAlias("diagnosed_anaphylaxis") private Boolean cdPhanVe;
    @JsonProperty("cd_may_day_cap_nang") @JsonAlias("diagnosed_severe_acute_urticaria") private Boolean cdMayDayCapNang;
    @JsonProperty("cd_may_day_cap_thong_thuong") @JsonAlias("diagnosed_common_acute_urticaria") private Boolean cdMayDayCapThongThuong;

    @JsonProperty("tien_su_benh_nen_da") @JsonAlias("underlying_skin_disease_history") private String tienSuBenhNenDa;
    @JsonProperty("tien_su_benh_nen_ho_hap") @JsonAlias("underlying_respiratory_disease_history") private String tienSuBenhNenHoHap;
    @JsonProperty("tien_su_benh_nen_tuan_hoan") @JsonAlias("underlying_circulatory_disease_history") private String tienSuBenhNenTuanHoan;
    @JsonProperty("tien_su_benh_tim_mach_ghi_ro") @JsonAlias("cardiovascular_history_details") private String tienSuBenhTimMachGhiRo;
    @JsonProperty("tien_su_benh_tieu_hoa_man_tinh_ghi_ro") @JsonAlias("chronic_gastrointestinal_history_details") private String tienSuBenhTieuHoaManTinhGhiRo;
    @JsonProperty("tien_su_benh_nen_tieu_hoa") @JsonAlias("underlying_gastrointestinal_disease_history") private String tienSuBenhNenTieuHoa;

    @JsonProperty("nhom_yeu_to_nghi_ngo") @JsonAlias("suspected_trigger_group") private String nhomYeuToNghiNgo;
    @JsonProperty("co_nghi_ngo_dot_nay") @JsonAlias("suspected_trigger_this_episode") private Boolean coNghiNgoDotNay;
    @JsonProperty("ten_yeu_to_nghi_ngo") @JsonAlias("suspected_trigger_name") private String tenYeuToNghiNgo;
    @JsonProperty("loai_tien_su") @JsonAlias("history_type") private String loaiTienSu;
    @JsonProperty("da_tung_phan_ung_truoc_day") @JsonAlias("previous_reaction") private Boolean daTungPhanUngTruocDay;

    @JsonProperty("thoi_gian_tiep_xuc_den_khoi_phat") @JsonAlias("exposure_to_onset_duration") private String thoiGianTiepXucDenKhoiPhat;
    @JsonProperty("thoi_gian_keo_dai_tb") @JsonAlias("average_duration") private String thoiGianKeoDaiTb;
    @JsonProperty("dot_gan_nhat_cach") @JsonAlias("time_since_last_episode") private String dotGanNhatCach;

    @JsonProperty("tien_su_phan_ve_ghi_ro") @JsonAlias("anaphylaxis_history_details") private String tienSuPhanVeGhiRo;
    @JsonProperty("tien_su_di_ung_ghi_ro") @JsonAlias("allergy_history_details") private String tienSuDiUngGhiRo;

    @JsonProperty("da_dieu_tri_benh_dot_nay") @JsonAlias("treated_for_current_episode") private Boolean daDieuTriBenhDotNay;
    @JsonProperty("tuoi_lan_dau_bi_benh") @JsonAlias("age_at_first_onset") private Integer tuoiLanDauBiBenh;
    @JsonProperty("so_lan_may_day_cap_truoc") @JsonAlias("previous_acute_urticaria_episode_count") private Integer soLanMayDayCapTruoc;
    @JsonProperty("benh_phu") @JsonAlias("comorbid_conditions") private String benhPhu;
}
