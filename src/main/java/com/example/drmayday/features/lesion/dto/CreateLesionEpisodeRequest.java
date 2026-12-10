package com.example.drmayday.features.lesion.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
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
public class CreateLesionEpisodeRequest {

    @JsonProperty("ho_so_man_id")
    @JsonAlias("chronic_record_id")
    private String hoSoManId;

    @JsonProperty("ten_dot_ton_thuong_da")
    @JsonAlias("lesion_episode_name")
    private String tenDotTonThuongDa;

    @JsonProperty("thoi_diem_xuat_hien")
    @JsonAlias("onset_at")
    private OffsetDateTime thoiDiemXuatHien;

    @JsonProperty("hoan_canh_xuat_hien")
    @JsonAlias("occurrence_context")
    private String hoanCanhXuatHien;

    @JsonProperty("hoan_canh_xuat_hien_khac")
    @JsonAlias("other_occurrence_context")
    private String hoanCanhXuatHienKhac;

    @JsonProperty("ten_thuoc_dung_gan_thoi_diem_xuat_hien")
    @JsonAlias("medication_used_near_onset")
    private String tenThuocDungGanThoiDiemXuatHien;

    @JsonProperty("thoi_gian_dung_thuoc_truoc_khi_xuat_hien")
    @JsonAlias("medication_duration_before_onset")
    private String thoiGianDungThuocTruocKhiXuatHien;

    @JsonProperty("don_vi_thoi_gian")
    @JsonAlias("time_unit")
    private String donViThoiGian;

    @JsonProperty("chi_tiet_dot_ton_thuong")
    @JsonAlias("episode_details")
    private String chiTietDotTonThuong;
}
