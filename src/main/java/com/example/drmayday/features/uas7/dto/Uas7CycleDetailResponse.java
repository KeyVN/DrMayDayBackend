package com.example.drmayday.features.uas7.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Uas7CycleDetailResponse {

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

    @JsonProperty("logs")
    private List<Uas7ScoreResponse> logs;
}
