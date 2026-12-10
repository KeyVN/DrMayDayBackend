package com.example.drmayday.features.stimulation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.ALWAYS)
public class StimulationTestSessionDetailResponse {

    @JsonProperty("stimulation_test_session_id")
    private Long stimulationTestSessionId;

    @JsonProperty("exam_id")
    private Long examId;

    @JsonProperty("antihistamine_discontinued")
    private Boolean antihistamineDiscontinued;

    @JsonProperty("antihistamine_discontinuation_days")
    private Integer antihistamineDiscontinuationDays;

    @JsonProperty("corticosteroid_discontinued")
    private Boolean corticosteroidDiscontinued;

    @JsonProperty("corticosteroid_discontinuation_days")
    private Integer corticosteroidDiscontinuationDays;

    @JsonProperty("results")
    private List<StimulationTestResultResponse> results;
}
