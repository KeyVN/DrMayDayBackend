package com.example.drmayday.features.prescription.dto;

import com.example.drmayday.entity.PrescriptionItem;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * Slide 7 (rx01 / ADR-0002) prescription item response matching DrMayDayMobile Zod schema.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SlidePrescriptionItemResponse {

    @JsonProperty("id")
    private String id;

    @JsonProperty("medicine_name")
    private String medicineName;

    @JsonProperty("dosage")
    private String dosage;

    @JsonProperty("frequency")
    private String frequency;

    @JsonProperty("duration")
    private String duration;

    @JsonProperty("instruction")
    private String instruction;

    public static SlidePrescriptionItemResponse from(PrescriptionItem item, Map<String, String> medicationNamesById) {
        return SlidePrescriptionItemResponse.builder()
                .id(item.getPrescriptionItemId() != null ? String.valueOf(item.getPrescriptionItemId()) : "")
                .medicineName(resolveMedicineName(item, medicationNamesById))
                .dosage(item.getDosage() != null ? item.getDosage() : "")
                .frequency(item.getFrequency() != null ? item.getFrequency() : "")
                .duration(item.getUsageDuration() != null ? item.getUsageDuration() : "")
                .instruction(item.getInstruction())
                .build();
    }

    private static String resolveMedicineName(PrescriptionItem item, Map<String, String> medicationNamesById) {
        if (item.getAdditionalMedicationName() != null && !item.getAdditionalMedicationName().isBlank()) {
            return item.getAdditionalMedicationName();
        }
        if (item.getMedication() != null && item.getMedication().getMedicationName() != null
                && !item.getMedication().getMedicationName().isBlank()) {
            return item.getMedication().getMedicationName();
        }
        if (item.getMedicationId() != null && medicationNamesById != null) {
            String catalogName = medicationNamesById.get(item.getMedicationId());
            if (catalogName != null && !catalogName.isBlank()) {
                return catalogName;
            }
        }
        return item.getMedicationId() != null ? item.getMedicationId() : "";
    }
}
