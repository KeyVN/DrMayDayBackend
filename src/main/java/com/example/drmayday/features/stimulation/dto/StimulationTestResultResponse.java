package com.example.drmayday.features.stimulation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.ALWAYS)
public class StimulationTestResultResponse {

    @JsonProperty("stimulation_test_result_id")
    private Long stimulationTestResultId;

    @JsonProperty("stimulation_test_session_id")
    private Long stimulationTestSessionId;

    @JsonProperty("test_type_id")
    private Long testTypeId;

    @JsonProperty("test_type_name")
    private String testTypeName;

    @JsonProperty("result")
    private String result;

    @JsonProperty("other_trigger_name")
    private String otherTriggerName;

    @JsonProperty("numeric_threshold")
    private BigDecimal numericThreshold;

    @JsonProperty("text_threshold")
    private String textThreshold;

    @JsonProperty("unit")
    private String unit;

    @JsonProperty("itch_nrs_score")
    private Integer itchNrsScore;

    @JsonProperty("pain_nrs_score")
    private Integer painNrsScore;

    @JsonProperty("burning_nrs_score")
    private Integer burningNrsScore;
}
