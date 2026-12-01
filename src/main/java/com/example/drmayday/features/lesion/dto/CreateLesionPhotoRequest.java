package com.example.drmayday.features.lesion.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Carries no Bean Validation annotations: the service validates in the order the spec fixes. Numbers
 * are BigDecimal so a fraction is rejected instead of being truncated.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateLesionPhotoRequest {

    @JsonProperty("attachment_id")
    private String attachmentId;

    @JsonProperty("episode_id")
    private String episodeId;

    @JsonProperty("location_id")
    private String locationId;

    @JsonProperty("captured_at")
    private OffsetDateTime photographedAt;

    @JsonProperty("progression_stage")
    private String progressionMilestone;

    @JsonProperty("diem_ngua_nrs")
    private BigDecimal itchNrsScore;

    @JsonProperty("diem_dau_nrs")
    private BigDecimal painNrsScore;

    @JsonProperty("diem_bong_rat_nrs")
    private BigDecimal burningNrsScore;

    @JsonProperty("wheal_count")
    private BigDecimal whealCount;

    @JsonProperty("local_auas_index")
    private BigDecimal localAuasIndex;

    @JsonProperty("photo_url")
    private String imageUrl;
}
