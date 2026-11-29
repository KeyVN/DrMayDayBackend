package com.example.drmayday.features.medicalrecord.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class VitalSignsResponse {

    @JsonProperty("vital_sign_id")
    private Long vitalSignId;

    @JsonProperty("exam_id")
    private Long examId;

    @JsonProperty("measured_at")
    private OffsetDateTime thoiDiemDo;

    @JsonProperty("doctor_id")
    private Long doctorId;

    @JsonProperty("consciousness_level")
    private String consciousnessLevel;

    @JsonProperty("temperature")
    private BigDecimal temperature;

    @JsonProperty("heart_rate")
    private Integer machLanPhut;

    @JsonProperty("systolic_blood_pressure")
    private Integer huyetApTamThu;

    @JsonProperty("diastolic_blood_pressure")
    private Integer huyetApTamTruong;

    @JsonProperty("respiratory_rate")
    private Integer nhipThoLanPhut;

    @JsonProperty("oxygen_saturation")
    private BigDecimal spo2PhanTram;

    @JsonProperty("created_at")
    private OffsetDateTime createdAt;

    @JsonProperty("updated_at")
    private OffsetDateTime updatedAt;

    @com.fasterxml.jackson.annotation.JsonIgnore
    private Boolean coBatThuongCoQuan;

    @com.fasterxml.jackson.annotation.JsonIgnore
    private String batThuongCoQuanGhiRo;
}
