package com.example.drmayday.features.prescription.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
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

    @JsonProperty("thuoc_can_ngung")
    @JsonAlias("medication_to_stop")
    private String thuocCanNgung;

    @JsonProperty("ngung_tu_ngay")
    @JsonAlias("stop_from_date")
    private LocalDate ngungTuNgay;

    @JsonProperty("thoi_gian_ngung_ngay")
    @JsonAlias("duration_off_days")
    private Integer thoiGianNgungNgay;

    /** One of: Test huyet thanh tu than | Test kich thich | Khac. */
    @JsonProperty("muc_dich")
    @JsonAlias("purpose")
    private String mucDich;

    /** Required when muc_dich = Khac, must be absent otherwise. */
    @JsonProperty("muc_dich_khac_ghi_ro")
    @JsonAlias("other_purpose_details")
    private String mucDichKhacGhiRo;
}
