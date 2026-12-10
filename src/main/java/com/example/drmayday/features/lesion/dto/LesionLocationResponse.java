package com.example.drmayday.features.lesion.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class LesionLocationResponse {

    @JsonProperty("location_id")
    private Long locationId;

    @JsonProperty("episode_id")
    private Long episodeId;

    @JsonProperty("body_location")
    private String bodyLocation;

    @JsonProperty("onset_at")
    private OffsetDateTime onsetAt;

    @JsonProperty("related_medicine_name")
    private String relatedMedicationName;

    @JsonProperty("medication_duration_before_onset")
    private String medicationUseDurationBeforeOnset;

    @JsonProperty("occurrence_context")
    private String onsetContext;

    @JsonProperty("other_occurrence_context")
    private String otherOnsetContext;

    @JsonProperty("time_unit")
    private String durationUnit;

    @JsonProperty("created_at")
    private OffsetDateTime createdAt;
}
