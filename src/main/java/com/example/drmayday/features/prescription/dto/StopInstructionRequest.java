package com.example.drmayday.features.prescription.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StopInstructionRequest {

    @JsonProperty("medication_to_stop")
    @JsonAlias("thuoc_can_ngung")
    private String thuocCanNgung;

    @JsonProperty("stop_from_date")
    @JsonAlias("ngung_tu_ngay")
    private LocalDate ngungTuNgay;

    @JsonProperty("duration_off_days")
    @JsonAlias("thoi_gian_ngung_ngay")
    private Integer thoiGianNgungNgay;

    /** One of: Test huyet thanh tu than | Test kich thich | Khac. */
    @JsonProperty("purpose")
    @JsonAlias("muc_dich")
    private String mucDich;

    /** Required when purpose = Khac, must be absent otherwise. */
    @JsonProperty("other_purpose_details")
    @JsonAlias("muc_dich_khac_ghi_ro")
    private String mucDichKhacGhiRo;
}
