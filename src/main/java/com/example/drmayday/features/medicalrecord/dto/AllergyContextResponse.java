package com.example.drmayday.features.medicalrecord.dto;

import com.example.drmayday.entity.AllergyOnsetContext;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AllergyContextResponse {
    @JsonProperty("record_id") private Long recordId;
    @JsonProperty("allergy_context_id") private Long allergyContextId;
    @JsonProperty("suspected_food") private String suspectedFood;
    @JsonProperty("food_exposure_duration") private BigDecimal foodExposureDuration;
    @JsonProperty("previous_food_reaction") private Boolean previousFoodReaction;
    @JsonProperty("food_history_type") private String foodHistoryType;
    @JsonProperty("food_history_details") private String foodHistoryDetails;
    @JsonProperty("suspected_medication") private String suspectedMedication;
    @JsonProperty("medication_exposure_duration") private BigDecimal medicationExposureDuration;
    @JsonProperty("previous_medication_reaction") private Boolean previousMedicationReaction;
    @JsonProperty("medication_history_type") private String medicationHistoryType;
    @JsonProperty("medication_history_details") private String medicationHistoryDetails;
    @JsonProperty("suspected_insect") private String suspectedInsect;
    @JsonProperty("insect_exposure_duration") private BigDecimal insectExposureDuration;
    @JsonProperty("previous_insect_reaction") private Boolean previousInsectReaction;
    @JsonProperty("insect_history_type") private String insectHistoryType;
    @JsonProperty("insect_history_details") private String insectHistoryDetails;
    @JsonProperty("other_suspected_trigger") private String otherSuspectedTrigger;
    @JsonProperty("other_symptom_duration") private BigDecimal otherSymptomDuration;
    @JsonProperty("previous_other_trigger_reaction") private Boolean previousOtherTriggerReaction;
    @JsonProperty("other_trigger_history_type") private String otherTriggerHistoryType;
    @JsonProperty("other_trigger_history_details") private String otherTriggerHistoryDetails;

    public static AllergyContextResponse from(AllergyOnsetContext entity) {
        return AllergyContextResponse.builder()
                .recordId(entity.getMedicalRecordId())
                .allergyContextId(entity.getAllergyOnsetContextId())
                .suspectedFood(entity.getSuspectedFoodTrigger())
                .foodExposureDuration(entity.getFoodTriggerDuration())
                .previousFoodReaction(entity.getPreviousFoodReaction())
                .foodHistoryType(entity.getFoodHistoryType())
                .foodHistoryDetails(entity.getFoodHistoryDescription())
                .suspectedMedication(entity.getSuspectedMedicationTrigger())
                .medicationExposureDuration(entity.getMedicationTriggerDuration())
                .previousMedicationReaction(entity.getPreviousMedicationReaction())
                .medicationHistoryType(entity.getMedicationHistoryType())
                .medicationHistoryDetails(entity.getMedicationHistoryDescription())
                .suspectedInsect(entity.getSuspectedInsectTrigger())
                .insectExposureDuration(entity.getInsectTriggerDuration())
                .previousInsectReaction(entity.getPreviousInsectReaction())
                .insectHistoryType(entity.getInsectHistoryType())
                .insectHistoryDetails(entity.getInsectHistoryDescription())
                .otherSuspectedTrigger(entity.getSuspectedOtherTrigger())
                .otherSymptomDuration(entity.getOtherDuration())
                .previousOtherTriggerReaction(entity.getPreviousOtherReaction())
                .otherTriggerHistoryType(entity.getOtherHistoryType())
                .otherTriggerHistoryDetails(entity.getOtherHistoryDescription())
                .build();
    }
}
