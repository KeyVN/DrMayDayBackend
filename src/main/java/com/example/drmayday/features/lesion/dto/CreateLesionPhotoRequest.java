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

    @JsonProperty("thoi_diem_chup")
    private OffsetDateTime photographedAt;

    @JsonProperty("moc_tien_trien")
    private String progressionMilestone;

    @JsonProperty("diem_ngua_nrs")
    private BigDecimal itchNrsScore;

    @JsonProperty("diem_dau_nrs")
    private BigDecimal painNrsScore;

    @JsonProperty("diem_bong_rat_nrs")
    private BigDecimal burningNrsScore;

    @JsonProperty("so_luong_not_san")
    private BigDecimal whealCount;

    @JsonProperty("chi_so_auas_cuc_bo")
    private BigDecimal localAuasIndex;

    @JsonProperty("url_anh")
    private String imageUrl;
}
