package com.example.drmayday.features.stimulation.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpsertStimulationTestSessionRequest {

    @JsonProperty("antihistamine_discontinued")
    private Boolean antihistamineDiscontinued;

    @JsonProperty("antihistamine_discontinuation_days")
    private Integer antihistamineDiscontinuationDays;

    @JsonProperty("corticosteroid_discontinued")
    private Boolean corticosteroidDiscontinued;

    @JsonProperty("corticosteroid_discontinuation_days")
    private Integer corticosteroidDiscontinuationDays;
}
