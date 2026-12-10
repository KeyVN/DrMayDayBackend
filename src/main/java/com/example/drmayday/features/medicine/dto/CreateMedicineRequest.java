package com.example.drmayday.features.medicine.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateMedicineRequest {

    @JsonProperty("medicine_id")
    private String medicineId;

    @JsonProperty("medicine_name")
    private String medicineName;

    @JsonProperty("active_ingredient")
    private String activeIngredient;

    @JsonProperty("treatment_group")
    private String treatmentGroup;
}
