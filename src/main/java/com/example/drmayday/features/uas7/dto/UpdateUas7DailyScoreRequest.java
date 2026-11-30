package com.example.drmayday.features.uas7.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateUas7DailyScoreRequest {

    @JsonProperty("hss_score")
    @JsonAlias({"hssScore", "diem_san_phu_hss"})
    private Integer hssScore;

    @JsonProperty("iss_score")
    @JsonAlias({"issScore", "diem_ngua_iss"})
    private Integer issScore;

    @JsonProperty("medication_adherence_status")
    @JsonAlias({"medicationAdherenceStatus", "trang_thai_dung_thuoc"})
    private String medicationAdherenceStatus;

    @JsonProperty("daily_status")
    @JsonAlias({"dailyStatus", "trang_thai_ngay"})
    private String dailyStatus;
}
