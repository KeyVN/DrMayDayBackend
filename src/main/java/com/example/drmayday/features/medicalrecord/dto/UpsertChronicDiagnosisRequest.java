package com.example.drmayday.features.medicalrecord.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class UpsertChronicDiagnosisRequest {
    @NotNull(message = "2001")
    @JsonProperty("record_id")
    private Long recordId;

    @JsonProperty("chan_doan_chinh") @JsonAlias("primary_diagnosis") private String chanDoanChinh;
    @JsonProperty("phan_nhom_csu") @JsonAlias("csu_subtype") private String phanNhomCsu;
    @JsonProperty("chung_da_ve_noi") @JsonAlias("dermographism") private Boolean chungDaVeNoi;
    @JsonProperty("may_day_cholinergic") @JsonAlias("cholinergic_urticaria") private Boolean mayDayCholinergic;
    @JsonProperty("may_day_do_lanh") @JsonAlias("cold_urticaria") private Boolean mayDayDoLanh;
    @JsonProperty("may_day_adrenergic") @JsonAlias("adrenergic_urticaria") private Boolean mayDayAdrenergic;
    @JsonProperty("may_day_do_nuoc") @JsonAlias("aquagenic_urticaria") private Boolean mayDayDoNuoc;
    @JsonProperty("may_day_do_anh_sang") @JsonAlias("solar_urticaria") private Boolean mayDayDoAnhSang;
    @JsonProperty("may_day_cam_ung_khac") @JsonAlias("other_inducible_urticaria") private Boolean mayDayCamUngKhac;
    @JsonProperty("may_day_cam_ung_khac_ghi_ro") @JsonAlias("other_inducible_urticaria_details") private String mayDayCamUngKhacGhiRo;
    @JsonProperty("bieu_hien_qua_trinh_benh") @JsonAlias("disease_course_manifestation") private String bieuHienQuaTrinhBenh;
}
