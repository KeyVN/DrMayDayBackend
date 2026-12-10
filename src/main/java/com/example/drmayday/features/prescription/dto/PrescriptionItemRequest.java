package com.example.drmayday.features.prescription.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** One medication line. Exactly one of ma_thuoc / ten_thuoc_bo_sung must be set. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PrescriptionItemRequest {

    @JsonProperty("ma_thuoc")
    @JsonAlias("medicine_id")
    private String maThuoc;

    @JsonProperty("ten_thuoc_bo_sung")
    @JsonAlias("custom_medicine_name")
    private String tenThuocBoSung;

    @JsonProperty("medicine_name")
    private String medicineName;

    @JsonProperty("lieu_dung")
    private String lieuDung;

    @JsonProperty("dosage")
    private String dosage;

    @JsonProperty("frequency")
    private String frequency;

    @JsonProperty("thoi_gian_dung")
    private String thoiGianDung;

    @JsonProperty("duration")
    private String duration;

    @JsonProperty("instruction")
    private String instruction;

    @JsonProperty("ma_ke_hoach_dieu_tri")
    @JsonAlias("treatment_plan_id")
    private String maKeHoachDieuTri;
}
