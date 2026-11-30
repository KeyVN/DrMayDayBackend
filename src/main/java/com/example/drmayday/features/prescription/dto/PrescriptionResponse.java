package com.example.drmayday.features.prescription.dto;

import com.example.drmayday.entity.Prescription;
import com.example.drmayday.entity.PrescriptionItem;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PrescriptionResponse {

    @JsonProperty("prescription_id")
    private String prescriptionId;

    @JsonProperty("record_id")
    private String recordId;

    @JsonProperty("prescribed_date")
    private LocalDate ngayKeDon;

    @JsonProperty("prescription_status")
    private String trangThaiDon;

    @JsonProperty("treatment_notes")
    private String ghiChuDieuTri;

    @JsonProperty("stop_medication_next_time")
    private Boolean ngungThuocLanSau;

    @JsonProperty("medications_to_stop_before_follow_up")
    private String thuocCanNgungTruocTaiKham;

    @JsonProperty("created_at")
    private OffsetDateTime createdAt;

    @JsonProperty("updated_at")
    private OffsetDateTime updatedAt;

    @JsonProperty("items")
    private List<PrescriptionItemResponse> items;

    public static PrescriptionResponse from(Prescription prescription, List<PrescriptionItem> items) {
        return PrescriptionResponse.builder()
                .prescriptionId(String.valueOf(prescription.getPrescriptionId()))
                .recordId(String.valueOf(prescription.getMedicalRecordId()))
                .ngayKeDon(prescription.getPrescriptionDate())
                .trangThaiDon(prescription.getPrescriptionStatus())
                .ghiChuDieuTri(prescription.getTreatmentNotes())
                .ngungThuocLanSau(Boolean.TRUE.equals(prescription.getStopMedicationAtNextVisit()))
                .thuocCanNgungTruocTaiKham(prescription.getMedicationsToStopBeforeFollowUp())
                .createdAt(prescription.getCreatedAt())
                .updatedAt(prescription.getUpdatedAt())
                .items(items.stream().map(PrescriptionItemResponse::from).toList())
                .build();
    }
}
