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
