package com.example.drmayday.features.stimulation.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Getter
@NoArgsConstructor
public class UpdateStimulationTestResultRequest {

    @JsonProperty("test_type_id")
    private Long testTypeId;
    @JsonIgnore
    private boolean testTypeIdPresent;

    @JsonProperty("result")
    private String result;
    @JsonIgnore
    private boolean resultPresent;

    @JsonProperty("other_trigger_name")
    private String otherTriggerName;
    @JsonIgnore
    private boolean otherTriggerNamePresent;

    @JsonProperty("numeric_threshold")
    private BigDecimal numericThreshold;
    @JsonIgnore
    private boolean numericThresholdPresent;

    @JsonProperty("text_threshold")
    private String textThreshold;
    @JsonIgnore
    private boolean textThresholdPresent;

    @JsonProperty("unit")
    private String unit;
    @JsonIgnore
    private boolean unitPresent;

    @JsonProperty("itch_nrs_score")
    private Integer itchNrsScore;
    @JsonIgnore
    private boolean itchNrsScorePresent;

    @JsonProperty("pain_nrs_score")
    private Integer painNrsScore;
    @JsonIgnore
    private boolean painNrsScorePresent;

    @JsonProperty("burning_nrs_score")
    private Integer burningNrsScore;
    @JsonIgnore
    private boolean burningNrsScorePresent;

    public void setTestTypeId(Long testTypeId) {
        this.testTypeId = testTypeId;
        this.testTypeIdPresent = true;
    }

    public void setResult(String result) {
        this.result = result;
        this.resultPresent = true;
    }

    public void setOtherTriggerName(String otherTriggerName) {
        this.otherTriggerName = otherTriggerName;
        this.otherTriggerNamePresent = true;
    }

    public void setNumericThreshold(BigDecimal numericThreshold) {
        this.numericThreshold = numericThreshold;
        this.numericThresholdPresent = true;
    }

    public void setTextThreshold(String textThreshold) {
        this.textThreshold = textThreshold;
        this.textThresholdPresent = true;
    }

    public void setUnit(String unit) {
        this.unit = unit;
        this.unitPresent = true;
    }

    public void setItchNrsScore(Integer itchNrsScore) {
        this.itchNrsScore = itchNrsScore;
        this.itchNrsScorePresent = true;
    }

    public void setPainNrsScore(Integer painNrsScore) {
        this.painNrsScore = painNrsScore;
        this.painNrsScorePresent = true;
    }

    public void setBurningNrsScore(Integer burningNrsScore) {
        this.burningNrsScore = burningNrsScore;
        this.burningNrsScorePresent = true;
    }

    @JsonIgnore
    public boolean hasUpdates() {
        return testTypeIdPresent || resultPresent || otherTriggerNamePresent
                || numericThresholdPresent || textThresholdPresent || unitPresent
                || itchNrsScorePresent || painNrsScorePresent || burningNrsScorePresent;
    }
}
