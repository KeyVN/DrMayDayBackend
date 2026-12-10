package com.example.drmayday.features.lesion.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * A null field keeps the stored value, a blank moc_tien_trien or url_anh clears it. There is no
 * attachment_id, episode_id or location_id: a photo never changes its file or parents.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateLesionPhotoRequest {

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
