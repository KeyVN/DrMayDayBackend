package com.example.drmayday.features.lesion.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

/** Carries no Bean Validation annotations: the service validates in the order the spec fixes. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateLesionLocationRequest {

    @JsonProperty("episode_id")
    private String episodeId;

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
