package com.example.drmayday.features.lesion.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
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
@JsonInclude(JsonInclude.Include.NON_NULL)
public class LesionPhotoResponse {

    @JsonProperty("photo_id")
    private Long photoId;

    @JsonProperty("attachment_id")
    private Long attachmentId;

    @JsonProperty("episode_id")
    private Long episodeId;

    @JsonProperty("location_id")
    private Long locationId;

    @JsonProperty("captured_at")
    private OffsetDateTime photographedAt;

    @JsonProperty("progression_stage")
    private String progressionMilestone;

    @JsonProperty("diem_ngua_nrs")
    private Short itchNrsScore;

    @JsonProperty("diem_dau_nrs")
    private Short painNrsScore;

    @JsonProperty("diem_bong_rat_nrs")
    private Short burningNrsScore;

    @JsonProperty("wheal_count")
    private Integer whealCount;

    @JsonProperty("local_auas_index")
    private BigDecimal localAuasIndex;

    @JsonProperty("photo_url")
    private String imageUrl;

    @JsonProperty("created_at")
    private OffsetDateTime createdAt;

    @JsonProperty("attachment")
    private AttachmentLink attachment;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class AttachmentLink {

        @JsonProperty("attachment_id")
        private Long attachmentId;

        @JsonProperty("file_url")
        private String url;
    }
}
