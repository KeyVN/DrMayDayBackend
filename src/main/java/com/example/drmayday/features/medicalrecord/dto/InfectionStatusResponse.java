package com.example.drmayday.features.medicalrecord.dto;

import com.example.drmayday.entity.InfectionStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class InfectionStatusResponse {
    @JsonProperty("record_id") private Long recordId;
    @JsonProperty("infection_status_id") private Long infectionStatusId;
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

    public static InfectionStatusResponse from(InfectionStatus entity) {
        return InfectionStatusResponse.builder()
                .recordId(entity.getMedicalRecordId())
                .infectionStatusId(entity.getInfectionStatusId())
                .cough(entity.getRespiratoryCough())
                .soreThroat(entity.getRespiratorySoreThroat())
                .sneezing(entity.getRespiratorySneezing())
                .runnyNose(entity.getRespiratoryRunnyNose())
                .respiratorySymptomDuration(entity.getRespiratoryDuration())
                .respiratorySymptomInterval(entity.getRespiratoryInterval())
                .painfulUrination(entity.getUrinaryPainfulUrination())
                .burningUrination(entity.getUrinaryBurningUrination())
                .urinarySymptomDuration(entity.getUrinaryDuration())
                .urinarySymptomInterval(entity.getUrinaryInterval())
                .acne(entity.getSkinAcne())
                .skinAbscess(entity.getSkinBoils())
                .skinSymptomDuration(entity.getSkinDuration())
                .skinSymptomInterval(entity.getSkinInterval())
                .otherInfectionDetails(entity.getOtherDescription())
                .otherSymptomDuration(entity.getOtherDuration())
                .otherSymptomInterval(entity.getOtherInterval())
                .build();
    }
}
