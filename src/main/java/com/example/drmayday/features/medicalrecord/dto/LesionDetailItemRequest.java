package com.example.drmayday.features.medicalrecord.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LesionDetailItemRequest {

    // CAP fields
    @JsonProperty("vi_tri_ton_thuong") @JsonAlias("location")
    private String viTriTonThuong;

    @JsonProperty("vi_tri")
    private String viTri;

    @JsonProperty("loai_ton_thuong")
    @JsonAlias("lesion_type")
    private String loaiTonThuong;

    @JsonProperty("kich_thuoc_mm")
    private BigDecimal kichThuocMm;

    @JsonProperty("mau_sac")
    @JsonAlias("other_lesion_type")
    private String mauSac;

    @JsonProperty("thoi_gian_ton_tai_gio")
    @JsonAlias("average_duration")
    private BigDecimal thoiGianTonTaiGio;

    @JsonProperty("mo_ta_chi_tiet")
    @JsonAlias("special_location_details")
    private String moTaChiTiet;

    // MAN fields
    @JsonProperty("ma_dac_diem_san_phu")
    @JsonAlias("wheal_characteristic_id")
    private String maDacDiemSanPhu;

    @JsonProperty("gia_tri_ghi_nhan")
    private String giaTriGhiNhan;

    @JsonProperty("vi_tri_ghi_nhan")
    private String viTriGhiNhan;

    @JsonProperty("ghi_chu")
    private String ghiChu;

    @JsonProperty("maximum_size_mm") private BigDecimal maximumSizeMm;
    @JsonProperty("minimum_size_mm") private BigDecimal minimumSizeMm;
    @JsonProperty("uniform_size_mm") private BigDecimal uniformSizeMm;
    @JsonProperty("size_type") private String sizeType;
    @JsonProperty("progression") private String progression;
    @JsonProperty("wheal_count") private Integer whealCount;
    @JsonProperty("associated_angioedema") private Boolean associatedAngioedema;
    @JsonProperty("size") private BigDecimal size;
    @JsonProperty("duration") private BigDecimal duration;
    @JsonProperty("measured_at") private java.time.OffsetDateTime measuredAt;
    @JsonProperty("medication_status") private String medicationStatus;
    @JsonProperty("quantity") private Integer quantity;
}
