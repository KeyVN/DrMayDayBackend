package com.example.drmayday.features.medicalrecord.dto;

import com.example.drmayday.entity.ChronicUrticariaRecord;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ChronicDiagnosisResponse {
    @JsonProperty("record_id") private Long recordId;
    @JsonProperty("record_type") private String loaiBenhAn;
    @JsonProperty("primary_diagnosis") private String chanDoanChinh;
    @JsonProperty("csu_subtype") private String phanNhomCsu;
    @JsonProperty("dermographism") private Boolean chungDaVeNoi;
    @JsonProperty("cholinergic_urticaria") private Boolean mayDayCholinergic;
    @JsonProperty("cold_urticaria") private Boolean mayDayDoLanh;
    @JsonProperty("adrenergic_urticaria") private Boolean mayDayAdrenergic;
    @JsonProperty("aquagenic_urticaria") private Boolean mayDayDoNuoc;
    @JsonProperty("solar_urticaria") private Boolean mayDayDoAnhSang;
    @JsonProperty("other_inducible_urticaria") private Boolean mayDayCamUngKhac;
    @JsonProperty("other_inducible_urticaria_details") private String mayDayCamUngKhacGhiRo;
    @JsonProperty("disease_course_manifestation") private String bieuHienQuaTrinhBenh;

    public static ChronicDiagnosisResponse from(ChronicUrticariaRecord r) {
        return ChronicDiagnosisResponse.builder()
                .recordId(r.getMedicalRecordId())
                .loaiBenhAn("MAN")
                .chanDoanChinh(r.getPrimaryDiagnosis())
                .phanNhomCsu(r.getCsuSubtype())
                .chungDaVeNoi(r.getDermographism())
                .mayDayCholinergic(r.getCholinergicUrticaria())
                .mayDayDoLanh(r.getColdUrticaria())
                .mayDayAdrenergic(r.getAdrenergicUrticaria())
                .mayDayDoNuoc(r.getAquagenicUrticaria())
                .mayDayDoAnhSang(r.getSolarUrticaria())
                .mayDayCamUngKhac(r.getOtherInducibleUrticaria())
                .mayDayCamUngKhacGhiRo(r.getOtherInducibleUrticariaDescription())
                .bieuHienQuaTrinhBenh(r.getDiseaseCourseManifestation())
                .build();
    }
}
