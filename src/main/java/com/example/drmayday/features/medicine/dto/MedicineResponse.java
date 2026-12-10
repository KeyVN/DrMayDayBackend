package com.example.drmayday.features.medicine.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.ALWAYS)
public class MedicineResponse {

    @JsonProperty("medicine_id")
    private String medicineId;

    @JsonProperty("medicine_name")
    private String medicineName;

    @JsonProperty("active_ingredient")
    private String activeIngredient;

    @JsonProperty("treatment_group")
    private String treatmentGroup;

    @JsonProperty("created_at")
    private OffsetDateTime createdAt;

    @JsonProperty("updated_at")
    private OffsetDateTime updatedAt;
}
