package com.example.drmayday.features.uas7.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class Uas7CycleResponse {

    @JsonProperty("cycle_id")
    private String cycleId;

    @JsonProperty("patient_id")
    private String patientId;

    @JsonProperty("start_date")
    private LocalDate ngayBatDau;

    @JsonProperty("end_date")
    private LocalDate ngayKetThuc;

    @JsonProperty("cycle_status")
    private String trangThaiChuKy;

    @JsonProperty("eligible_day_count")
    private Integer soNgayHopLe;

    @JsonProperty("created_at")
    private OffsetDateTime thoiDiemTao;

    @JsonProperty("updated_at")
    private OffsetDateTime thoiDiemCapNhat;
}
