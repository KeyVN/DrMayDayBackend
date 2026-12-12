package com.example.drmayday.features.medicalrecord.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Getter
@NoArgsConstructor
public class UpsertPromsRequest {

    @JsonProperty("uct_score")
    private Integer uctScore;
    @JsonIgnore
    private boolean uctScoreSet;

    @JsonProperty("aect_score")
    private Integer aectScore;
    @JsonIgnore
    private boolean aectScoreSet;

    @JsonProperty("act_legacy_score")
    private Integer actLegacyScore;
    @JsonIgnore
    private boolean actLegacyScoreSet;

    @JsonProperty("dlqi_score")
    private Integer dlqiScore;
    @JsonIgnore
    private boolean dlqiScoreSet;

    @JsonProperty("cu_q2ol_score")
    private BigDecimal cuQ2olScore;
    @JsonIgnore
    private boolean cuQ2olScoreSet;

    public void setUctScore(Integer uctScore) {
        this.uctScore = uctScore;
        this.uctScoreSet = true;
    }

    public void setAectScore(Integer aectScore) {
        this.aectScore = aectScore;
        this.aectScoreSet = true;
    }

    public void setActLegacyScore(Integer actLegacyScore) {
        this.actLegacyScore = actLegacyScore;
        this.actLegacyScoreSet = true;
    }

    public void setDlqiScore(Integer dlqiScore) {
        this.dlqiScore = dlqiScore;
        this.dlqiScoreSet = true;
    }

    public void setCuQ2olScore(BigDecimal cuQ2olScore) {
        this.cuQ2olScore = cuQ2olScore;
        this.cuQ2olScoreSet = true;
    }
}
