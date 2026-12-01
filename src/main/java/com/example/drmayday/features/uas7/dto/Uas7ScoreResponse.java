package com.example.drmayday.features.uas7.dto;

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
public class Uas7ScoreResponse {

    @JsonProperty("uas7_id")
    private String uas7Id;

    @JsonProperty("record_id")
    private String recordId;

    @JsonProperty("cycle_id")
    private String cycleId;

    @JsonProperty("hss_score")
    private Integer hssScore;

    @JsonProperty("iss_score")
    private Integer issScore;

    @JsonProperty("total_score")
    private Integer totalScore;

    @JsonProperty("score_date")
    private LocalDate ngayChamDiem;

    @JsonProperty("cycle_day_number")
    private Integer ngayThuMayTrongChuKy;

    @JsonProperty("daily_status")
    private String trangThaiNgay;

    @JsonProperty("medication_adherence_status")
    private String trangThaiDungThuoc;

    @JsonProperty("created_at")
    private OffsetDateTime createdAt;
}
