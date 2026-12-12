package com.example.drmayday.features.medicalrecord.dto;

import com.example.drmayday.entity.PromsResult;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PromsResultResponse {

    @JsonProperty("proms_result_id")
    private Long promsResultId;

    @JsonProperty("exam_id")
    private Long examId;

    @JsonProperty("uct_score")
    private Integer uctScore;

    @JsonProperty("aect_score")
    private Integer aectScore;

    @JsonProperty("act_legacy_score")
    private Integer actLegacyScore;

    @JsonProperty("dlqi_score")
    private Integer dlqiScore;

    @JsonProperty("cu_q2ol_score")
    private BigDecimal cuQ2olScore;

    @JsonProperty("updated_at")
    private OffsetDateTime updatedAt;

    public static PromsResultResponse empty(Long examId) {
        return PromsResultResponse.builder()
                .examId(examId)
                .build();
    }

    public static PromsResultResponse from(PromsResult entity) {
        return PromsResultResponse.builder()
                .promsResultId(entity.getPromsResultId())
                .examId(entity.getChronicVisitId())
                .uctScore(entity.getUctScore() != null ? entity.getUctScore().intValue() : null)
                .aectScore(entity.getAectScore() != null ? entity.getAectScore().intValue() : null)
                .actLegacyScore(entity.getActLegacyScore() != null ? entity.getActLegacyScore().intValue() : null)
                .dlqiScore(entity.getDlqiScore() != null ? entity.getDlqiScore().intValue() : null)
                .cuQ2olScore(entity.getCuQ2olScore())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
