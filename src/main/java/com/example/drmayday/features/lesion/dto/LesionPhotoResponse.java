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
    private String photoId;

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
    private Short itchNrsScore;

    @JsonProperty("diem_dau_nrs")
    private Short painNrsScore;

    @JsonProperty("diem_bong_rat_nrs")
    private Short burningNrsScore;

    @JsonProperty("so_luong_not_san")
    private Integer whealCount;

    @JsonProperty("chi_so_auas_cuc_bo")
    private BigDecimal localAuasIndex;

    @JsonProperty("url_anh")
    private String imageUrl;

    @JsonProperty("thoi_diem_tao")
    private OffsetDateTime createdAt;

    @JsonProperty("attachment")
    private AttachmentLink attachment;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class AttachmentLink {

        @JsonProperty("attachment_id")
        private String attachmentId;

        @JsonProperty("duong_dan_url")
        private String url;
    }
}
