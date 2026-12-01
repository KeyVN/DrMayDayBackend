package com.example.drmayday.features.uas7.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Uas7DailyScoreResponse {

    @JsonProperty("uas7_score_id")
    private Long uas7ScoreId;

    @JsonProperty("cycle_id")
    private Long cycleId;

    @JsonProperty("chronic_record_id")
    private Long chronicRecordId;

    @JsonProperty("patient_id")
    private Long patientId;

    @JsonProperty("score_date")
    private LocalDate scoreDate;

    @JsonProperty("cycle_day_number")
    private Integer cycleDayNumber;

    @JsonProperty("hss_score")
    private Integer hssScore;

    @JsonProperty("iss_score")
    private Integer issScore;

    @JsonProperty("daily_uas_score")
    private Integer dailyUasScore;

    @JsonProperty("medication_adherence_status")
    private String medicationAdherenceStatus;

    @JsonProperty("daily_status")
    private String dailyStatus;

    @JsonProperty("updated_at")
    private OffsetDateTime updatedAt;
}
