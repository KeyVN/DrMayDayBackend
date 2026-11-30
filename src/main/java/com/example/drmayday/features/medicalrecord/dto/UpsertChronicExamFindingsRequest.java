package com.example.drmayday.features.medicalrecord.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpsertChronicExamFindingsRequest {

    @NotBlank(message = "Thiếu tham số bắt buộc: exam_id")
    @JsonProperty("exam_id")
    private String examId;

    @JsonProperty("hien_tai_co_san_phu") @JsonAlias("currently_has_wheals")
    private Boolean hienTaiCoSanPhu;

    @JsonProperty("co_anh_san_phu")
    private Boolean coAnhSanPhu;

    @JsonProperty("uu_the_ngau_nhien") @JsonAlias("spontaneous_urticaria_predominant")
    private Boolean uuTheNgauNhien;

    @JsonProperty("thoi_gian_ton_tai_san_phu")
    private String thoiGianTonTaiSanPhu;

    @JsonProperty("trong_dot_co_phu_mach") @JsonAlias("angioedema_during_episode")
    private Boolean trongDotCoPhuMach;

    @JsonProperty("hien_tai_co_phu_mach") @JsonAlias("currently_has_angioedema")
    private Boolean hienTaiCoPhuMach;

    @JsonProperty("co_anh_phu_mach")
    private Boolean coAnhPhuMach;

    @JsonProperty("phu_vi_tri_mat") @JsonAlias("eyelid_swelling")
    private Boolean phuViTriMat;

    @JsonProperty("phu_vi_tri_moi") @JsonAlias("lip_swelling")
    private Boolean phuViTriMoi;

    @JsonProperty("phu_vi_tri_luoi") @JsonAlias("tongue_swelling")
    private Boolean phuViTriLuoi;

    @JsonProperty("phu_vi_tri_thanh_quan") @JsonAlias("laryngeal_swelling")
    private Boolean phuViTriThanhQuan;

    @JsonProperty("phu_vi_tri_ban_tay_chan")
    private Boolean phuViTriBanTayChan;

    @JsonProperty("phu_vi_tri_bo_phan_sinh_duc") @JsonAlias("genital_swelling")
    private Boolean phuViTriBoPhanSinhDuc;

    @JsonProperty("phu_vi_tri_khac") @JsonAlias("swelling_at_other_sites")
    private Boolean phuViTriKhac;

    @JsonProperty("phu_vi_tri_khac_ghi_ro") @JsonAlias("other_swelling_site_details")
    private String phuViTriKhacGhiRo;

    @JsonProperty("thoi_gian_ton_tai_phu_mach") @JsonAlias("angioedema_duration_without_medication")
    private String thoiGianTonTaiPhuMach;

    @JsonProperty("diem_aas7") @JsonAlias("aas7_score")
    private Integer diemAas7;

    @JsonProperty("chan_doan_tai_kham")
    @JsonAlias("follow_up_diagnosis")
    private String chanDoanTaiKham;

    @JsonProperty("wheal_locations")
    private String whealLocations;
    @JsonProperty("wheal_exacerbating_factors")
    private String whealExacerbatingFactors;
    @JsonProperty("wheal_occurrence_context")
    private String whealOccurrenceContext;
    @JsonProperty("angioedema_episode_count")
    private Integer angioedemaEpisodeCount;
    @JsonProperty("angioedema_occurrence_context")
    private String angioedemaOccurrenceContext;
    @JsonProperty("severe_angioedema_hospitalization_count")
    private Integer severeAngioedemaHospitalizationCount;
    @JsonProperty("angioedema_duration_with_medication")
    private String angioedemaDurationWithMedication;
    @JsonProperty("angioedema_side")
    private String angioedemaSide;
    @JsonProperty("spontaneous_urticaria_duration_weeks")
    private java.math.BigDecimal spontaneousUrticariaDurationWeeks;
    @JsonProperty("inducible_urticaria_predominant")
    private Boolean inducibleUrticariaPredominant;
    @JsonProperty("inducible_urticaria_duration_weeks")
    private java.math.BigDecimal inducibleUrticariaDurationWeeks;
    @JsonProperty("equivalent_urticaria_pattern")
    private Boolean equivalentUrticariaPattern;
    @JsonProperty("urticaria_pattern_unknown")
    private Boolean urticariaPatternUnknown;
    @JsonProperty("onset_order_relative_to_wheals")
    private String onsetOrderRelativeToWheals;
    @JsonProperty("angioedema_within_last_week")
    private Boolean angioedemaWithinLastWeek;
    @JsonProperty("occurrence_interval")
    private String occurrenceInterval;
    @JsonProperty("other_facial_swelling")
    private Boolean otherFacialSwelling;
    @JsonProperty("foot_swelling")
    private Boolean footSwelling;
    @JsonProperty("hand_swelling")
    private Boolean handSwelling;
    @JsonProperty("other_organ_abnormalities")
    private Boolean otherOrganAbnormalities;
    @JsonProperty("other_organ_abnormality_details")
    private String otherOrganAbnormalityDetails;
}
