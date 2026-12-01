package com.example.drmayday.features.prescription.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** One medication line. Exactly one of medicine_id / custom_medicine_name must be set. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PrescriptionItemRequest {

    @JsonProperty("medicine_id")
    @JsonAlias("ma_thuoc")
    private String maThuoc;

    @JsonProperty("custom_medicine_name")
    @JsonAlias("ten_thuoc_bo_sung")
    private String tenThuocBoSung;

    @JsonProperty("dosage")
    @JsonAlias("lieu_dung")
    private String lieuDung;

    @JsonProperty("duration")
    @JsonAlias("thoi_gian_dung")
    private String thoiGianDung;

    @JsonProperty("treatment_plan_id")
    @JsonAlias("ma_ke_hoach_dieu_tri")
    private String maKeHoachDieuTri;
}
