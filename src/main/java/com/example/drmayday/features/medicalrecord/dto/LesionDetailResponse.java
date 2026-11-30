package com.example.drmayday.features.medicalrecord.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class LesionDetailResponse {

    @JsonProperty("lesion_detail_id")
    private Long lesionDetailId;

    @JsonProperty("exam_id")
    private Long examId;

    @JsonProperty("record_type")
    private String loaiBenhAn;

    // CAP fields
    @JsonProperty("location")
    private String viTriTonThuong;

    @JsonProperty("lesion_type")
    private String loaiTonThuong;

    @JsonProperty("maximum_size_mm")
    private BigDecimal kichThuocMm;

    @JsonProperty("other_lesion_type")
    private String mauSac;

    @JsonProperty("average_duration")
    private BigDecimal thoiGianTonTaiGio;

    @JsonProperty("special_location_details")
    private String moTaChiTiet;

    // MAN fields
    @JsonProperty("wheal_characteristic_id")
    private Long maDacDiemSanPhu;

    @JsonProperty("wheal_characteristic_name")
    private String tenDacDiem;

    @com.fasterxml.jackson.annotation.JsonIgnore
    private String giaTriGhiNhan;

    @com.fasterxml.jackson.annotation.JsonIgnore
    private String viTriGhiNhan;

    @com.fasterxml.jackson.annotation.JsonIgnore
    private String ghiChu;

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
