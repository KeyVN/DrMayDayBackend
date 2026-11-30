package com.example.drmayday.features.medicalrecord.dto;

import com.example.drmayday.entity.PersonalMedicalHistory;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SelfHistoryResponse {
    @JsonIgnore private boolean created;

    @JsonProperty("record_id") private Long recordId;
    @JsonProperty("personal_history_id") private Long maTienSuBanThan;

    @JsonProperty("atopic_history") private String tienSuCoDia;
    @JsonProperty("atopic_dermatitis") private Boolean coDiaViemDaCoDia;
    @JsonProperty("asthma") private Boolean coDiaHen;
    @JsonProperty("allergic_rhinitis") private Boolean coDiaViemMuiDiUng;
    @JsonProperty("other_atopic_condition") private Boolean coDiaKhac;
    @JsonProperty("other_atopic_condition_details") private String coDiaKhacGhiRo;

    @JsonProperty("thyroid_disease_history") private Boolean tienSuTuyenGiap;
    @JsonProperty("thyroid_disease_details") private String tienSuTuyenGiapGhiRo;

    @JsonProperty("autoimmune_disease_history") private Boolean tienSuTuMien;
    @JsonProperty("autoimmune_disease_details") private String tienSuTuMienGhiRo;

    @JsonProperty("allergy_history") private String tienSuDiUng;
    @JsonProperty("drug_allergy") private Boolean diUngThuoc;
    @JsonProperty("drug_allergy_details") private String diUngThuocGhiRo;
    @JsonProperty("food_allergy") private Boolean diUngThucAn;
    @JsonProperty("food_allergy_details") private String diUngThucAnGhiRo;
    @JsonProperty("other_allergen_allergy") private Boolean diUngDiNguyenKhac;
    @JsonProperty("other_allergen_allergy_details") private String diUngDiNguyenKhacGhiRo;

    @JsonProperty("anaphylaxis_history") private Boolean tienSuPhanVe;
    @JsonProperty("anaphylaxis_history_details") private String tienSuPhanVeGhiRo;

    @JsonProperty("chronic_infection_history") private Boolean tienSuViemNhiemMan;
    @JsonProperty("chronic_infection_history_details") private String tienSuViemNhiemManGhiRo;

    @JsonProperty("other_disease_history") private Boolean tienSuBenhKhac;
    @JsonProperty("other_disease_history_details") private String tienSuBenhKhacGhiRo;

    public static SelfHistoryResponse from(PersonalMedicalHistory h) {
        return SelfHistoryResponse.builder()
                .recordId(h.getMedicalRecordId())
                .maTienSuBanThan(h.getPersonalMedicalHistoryId())
                .tienSuCoDia(h.getAtopicHistory())
                .coDiaViemDaCoDia(h.getAtopicDermatitis())
                .coDiaHen(h.getAsthma())
                .coDiaViemMuiDiUng(h.getAllergicRhinitis())
                .coDiaKhac(h.getOtherAtopicConditions())
                .coDiaKhacGhiRo(h.getOtherAtopicConditionsDescription())
                .tienSuTuyenGiap(h.getThyroidHistory())
                .tienSuTuyenGiapGhiRo(h.getThyroidHistoryDescription())
                .tienSuTuMien(h.getAutoimmuneHistory())
                .tienSuTuMienGhiRo(h.getAutoimmuneHistoryDescription())
                .tienSuDiUng(h.getAllergyHistory())
                .diUngThuoc(h.getMedicationAllergy())
                .diUngThuocGhiRo(h.getMedicationAllergyDescription())
                .diUngThucAn(h.getFoodAllergy())
                .diUngThucAnGhiRo(h.getFoodAllergyDescription())
                .diUngDiNguyenKhac(h.getOtherAllergy())
                .diUngDiNguyenKhacGhiRo(h.getOtherAllergyDescription())
                .tienSuPhanVe(h.getAnaphylaxisHistory())
                .tienSuPhanVeGhiRo(h.getAnaphylaxisHistoryDescription())
                .tienSuViemNhiemMan(h.getChronicInfectionHistory())
                .tienSuViemNhiemManGhiRo(h.getChronicInfectionHistoryDescription())
                .tienSuBenhKhac(h.getOtherMedicalHistory())
                .tienSuBenhKhacGhiRo(h.getOtherMedicalHistoryDescription())
                .build();
    }
}
