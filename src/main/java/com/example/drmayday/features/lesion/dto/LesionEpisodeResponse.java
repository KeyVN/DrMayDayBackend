package com.example.drmayday.features.lesion.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class LesionEpisodeResponse {

    @JsonProperty("episode_id")
    private Long episodeId;

    @JsonProperty("patient_id")
    private Long patientId;

    @JsonProperty("chronic_record_id")
    private Long hoSoManId;

    @JsonProperty("lesion_episode_name")
    private String tenDotTonThuongDa;

    @JsonProperty("onset_at")
    private OffsetDateTime thoiDiemXuatHien;

    @JsonProperty("occurrence_context")
    private String hoanCanhXuatHien;

    @JsonProperty("other_occurrence_context")
    private String hoanCanhXuatHienKhac;

    @JsonProperty("medication_used_near_onset")
    private String tenThuocDungGanThoiDiemXuatHien;

    @JsonProperty("medication_duration_before_onset")
    private String thoiGianDungThuocTruocKhiXuatHien;

    @JsonProperty("time_unit")
    private String donViThoiGian;

    @JsonProperty("episode_details")
    private String chiTietDotTonThuong;

    @JsonProperty("created_at")
    private OffsetDateTime thoiDiemTao;
}
