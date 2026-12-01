package com.example.drmayday.features.prescription.dto;

import com.example.drmayday.entity.PrescriptionItem;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PrescriptionItemResponse {

    @JsonProperty("prescription_item_id")
    private String chiTietId;

    @JsonProperty("medicine_id")
    private String maThuoc;

    @JsonProperty("custom_medicine_name")
    private String tenThuocBoSung;

    @JsonProperty("dosage")
    private String lieuDung;

    @JsonProperty("duration")
    private String thoiGianDung;

    @JsonProperty("treatment_plan_id")
    private String maKeHoachDieuTri;

    public static PrescriptionItemResponse from(PrescriptionItem item) {
        return PrescriptionItemResponse.builder()
                .chiTietId(item.getPrescriptionItemId() == null ? null : String.valueOf(item.getPrescriptionItemId()))
                .maThuoc(item.getMedicationId())
                .tenThuocBoSung(item.getAdditionalMedicationName())
                .lieuDung(item.getDosage())
                .thoiGianDung(item.getUsageDuration())
                .maKeHoachDieuTri(item.getTreatmentPlanId())
                .build();
    }
}
