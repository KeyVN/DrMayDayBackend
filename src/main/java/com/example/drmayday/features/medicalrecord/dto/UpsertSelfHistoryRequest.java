package com.example.drmayday.features.medicalrecord.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import jakarta.validation.constraints.NotNull;

@Data
public class UpsertSelfHistoryRequest {
    @NotNull(message = "2001")
    @JsonProperty("record_id")
    private Long recordId;

    @JsonProperty("tien_su_co_dia") @JsonAlias("atopic_history") private String tienSuCoDia;
    @JsonProperty("co_dia_viem_da_co_dia") @JsonAlias("atopic_dermatitis") private Boolean coDiaViemDaCoDia;
    @JsonProperty("co_dia_hen") @JsonAlias("asthma") private Boolean coDiaHen;
    @JsonProperty("co_dia_viem_mui_di_ung") @JsonAlias("allergic_rhinitis") private Boolean coDiaViemMuiDiUng;
    @JsonProperty("co_dia_khac") @JsonAlias("other_atopic_condition") private Boolean coDiaKhac;
    @JsonProperty("co_dia_khac_ghi_ro") @JsonAlias("other_atopic_condition_details") private String coDiaKhacGhiRo;

    @JsonProperty("tien_su_tuyen_giap") @JsonAlias("thyroid_disease_history") private Boolean tienSuTuyenGiap;
    @JsonProperty("tien_su_tuyen_giap_ghi_ro") @JsonAlias("thyroid_disease_details") private String tienSuTuyenGiapGhiRo;

    @JsonProperty("tien_su_tu_mien") @JsonAlias("autoimmune_disease_history") private Boolean tienSuTuMien;
    @JsonProperty("tien_su_tu_mien_ghi_ro") @JsonAlias("autoimmune_disease_details") private String tienSuTuMienGhiRo;

    @JsonProperty("tien_su_di_ung") @JsonAlias("allergy_history") private String tienSuDiUng;
    @JsonProperty("di_ung_thuoc") @JsonAlias("drug_allergy") private Boolean diUngThuoc;
    @JsonProperty("di_ung_thuoc_ghi_ro") @JsonAlias("drug_allergy_details") private String diUngThuocGhiRo;
    @JsonProperty("di_ung_thuc_an") @JsonAlias("food_allergy") private Boolean diUngThucAn;
    @JsonProperty("di_ung_thuc_an_ghi_ro") @JsonAlias("food_allergy_details") private String diUngThucAnGhiRo;
    @JsonProperty("di_ung_di_nguyen_khac") @JsonAlias("other_allergen_allergy") private Boolean diUngDiNguyenKhac;
    @JsonProperty("di_ung_di_nguyen_khac_ghi_ro") @JsonAlias("other_allergen_allergy_details") private String diUngDiNguyenKhacGhiRo;

    @JsonProperty("tien_su_phan_ve") @JsonAlias("anaphylaxis_history") private Boolean tienSuPhanVe;
    @JsonProperty("tien_su_phan_ve_ghi_ro") @JsonAlias("anaphylaxis_history_details") private String tienSuPhanVeGhiRo;

    @JsonProperty("tien_su_viem_nhiem_man") @JsonAlias("chronic_infection_history") private Boolean tienSuViemNhiemMan;
    @JsonProperty("tien_su_viem_nhiem_man_ghi_ro") @JsonAlias("chronic_infection_history_details") private String tienSuViemNhiemManGhiRo;

    @JsonProperty("tien_su_benh_khac") @JsonAlias("other_disease_history") private Boolean tienSuBenhKhac;
    @JsonProperty("tien_su_benh_khac_ghi_ro") @JsonAlias("other_disease_history_details") private String tienSuBenhKhacGhiRo;
}
