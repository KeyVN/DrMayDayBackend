package com.example.drmayday.features.lesion.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Slide 9 Lesion Episode response aligned with `lesionEpisodeSchema` in DrMayDayMobile.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SlideLesionEpisodeResponse {

    @JsonProperty("id")
    private String id;

    @JsonProperty("medical_record_id")
    private String medicalRecordId;

    @JsonProperty("name")
    private String name;

    @JsonProperty("occurred_at")
    private OffsetDateTime occurredAt;

    @JsonProperty("context_tags")
    @Builder.Default
    private List<String> contextTags = List.of();

    @JsonProperty("context_other")
    private String contextOther;

    @JsonProperty("medication_name")
    private String medicationName;

    @JsonProperty("medication_taken_ago")
    private BigDecimal medicationTakenAgo;

    @JsonProperty("medication_unit")
    private String medicationUnit;

    @JsonProperty("description")
    private String description;

    @JsonProperty("created_at")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private OffsetDateTime createdAt;

    @JsonProperty("updated_at")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private OffsetDateTime updatedAt;
}
