package com.example.drmayday.features.prescription.dto;

import com.example.drmayday.entity.Prescription;
import com.example.drmayday.entity.PrescriptionItem;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/**
 * Slide 7 (rx01 / ADR-0002) prescription record response matching DrMayDayMobile Zod schema.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SlidePrescriptionRecordResponse {

    @JsonProperty("id")
    private String id;

    @JsonProperty("medical_record_id")
    private String medicalRecordId;

    @JsonProperty("note")
    private String note;

    @JsonProperty("created_at")
    private OffsetDateTime createdAt;

    @JsonProperty("items")
    private List<SlidePrescriptionItemResponse> items;

    public static SlidePrescriptionRecordResponse from(
            Prescription prescription,
            List<PrescriptionItem> items,
            Map<String, String> medicationNamesById) {
        OffsetDateTime effectiveCreatedAt = prescription.getCreatedAt() != null
                ? prescription.getCreatedAt()
                : (prescription.getUpdatedAt() != null ? prescription.getUpdatedAt() : OffsetDateTime.now());
        List<SlidePrescriptionItemResponse> mappedItems = items == null
                ? List.of()
                : items.stream()
                        .map(item -> SlidePrescriptionItemResponse.from(item, medicationNamesById))
                        .toList();
        return SlidePrescriptionRecordResponse.builder()
                .id(prescription.getPrescriptionId() != null ? String.valueOf(prescription.getPrescriptionId()) : "")
                .medicalRecordId(prescription.getMedicalRecordId() != null ? String.valueOf(prescription.getMedicalRecordId()) : "")
                .note(prescription.getTreatmentNotes())
                .createdAt(effectiveCreatedAt)
                .items(mappedItems)
                .build();
    }
}
