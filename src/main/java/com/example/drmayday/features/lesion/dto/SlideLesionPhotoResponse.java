package com.example.drmayday.features.lesion.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Slide 9 Lesion Photo response aligned with `lesionPhotoSchema` in DrMayDayMobile.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SlideLesionPhotoResponse {

    @JsonProperty("id")
    private String id;

    @JsonProperty("location_id")
    private String locationId;

    @JsonProperty("attachment_id")
    private String attachmentId;

    @JsonProperty("attachment")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private AttachmentSummary attachment;

    @JsonProperty("milestone")
    private String milestone;

    @JsonProperty("taken_at")
    private OffsetDateTime takenAt;

    @JsonProperty("itch_score")
    private Integer itchScore;

    @JsonProperty("pain_score")
    private Integer painScore;

    @JsonProperty("burn_score")
    private Integer burnScore;

    @JsonProperty("hives_count")
    private Integer hivesCount;

    @JsonProperty("local_auas")
    private BigDecimal localAuas;

    @JsonProperty("annotated_url")
    private String annotatedUrl;

    @JsonProperty("created_at")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private OffsetDateTime createdAt;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AttachmentSummary {

        @JsonProperty("id")
        private String id;

        @JsonProperty("file_url")
        private String fileUrl;
    }
}
