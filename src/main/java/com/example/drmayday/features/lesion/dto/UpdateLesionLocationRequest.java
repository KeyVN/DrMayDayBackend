package com.example.drmayday.features.lesion.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

/**
 * A null field keeps the stored value, a blank optional text field clears it. There is no
 * episode_id: a location never moves to another episode.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateLesionLocationRequest {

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
}
