package com.example.drmayday.features.medicalrecord.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class UpsertInfectionStatusRequest {
    @NotNull(message = "2001")
    @JsonProperty("record_id") private Long recordId;
    @JsonProperty("cough") private Boolean cough;
    @JsonProperty("sore_throat") private Boolean soreThroat;
    @JsonProperty("sneezing") private Boolean sneezing;
    @JsonProperty("runny_nose") private Boolean runnyNose;
    @JsonProperty("respiratory_symptom_duration") private BigDecimal respiratorySymptomDuration;
    @JsonProperty("respiratory_symptom_interval") private BigDecimal respiratorySymptomInterval;
    @JsonProperty("painful_urination") private Boolean painfulUrination;
    @JsonProperty("burning_urination") private Boolean burningUrination;
    @JsonProperty("urinary_symptom_duration") private BigDecimal urinarySymptomDuration;
    @JsonProperty("urinary_symptom_interval") private BigDecimal urinarySymptomInterval;
    @JsonProperty("acne") private Boolean acne;
    @JsonProperty("skin_abscess") private Boolean skinAbscess;
    @JsonProperty("skin_symptom_duration") private BigDecimal skinSymptomDuration;
    @JsonProperty("skin_symptom_interval") private BigDecimal skinSymptomInterval;
    @JsonProperty("other_infection_details") private String otherInfectionDetails;
    @JsonProperty("other_symptom_duration") private BigDecimal otherSymptomDuration;
    @JsonProperty("other_symptom_interval") private BigDecimal otherSymptomInterval;
}
