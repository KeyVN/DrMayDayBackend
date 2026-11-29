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

    @JsonProperty("vi_tri_co_the")
    private String bodyLocation;

    @JsonProperty("thoi_diem_xuat_hien")
    private OffsetDateTime onsetAt;

    @JsonProperty("ten_thuoc_lien_quan")
    private String relatedMedicationName;

    @JsonProperty("thoi_gian_dung_thuoc_truoc_khi_xuat_hien")
    private String medicationUseDurationBeforeOnset;

    @JsonProperty("hoan_canh_xuat_hien")
    private String onsetContext;

    @JsonProperty("hoan_canh_xuat_hien_khac")
    private String otherOnsetContext;

    @JsonProperty("don_vi_thoi_gian")
    private String durationUnit;
}
