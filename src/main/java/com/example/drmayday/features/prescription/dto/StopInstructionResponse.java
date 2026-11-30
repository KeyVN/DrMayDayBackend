package com.example.drmayday.features.prescription.dto;

import com.example.drmayday.entity.MedicationDiscontinuation;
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
public class StopInstructionResponse {

    @JsonProperty("stop_instruction_id")
    private String chiDanId;

    @JsonProperty("medication_to_stop")
    private String thuocCanNgung;

    @JsonProperty("stop_from_date")
    private LocalDate ngungTuNgay;

    @JsonProperty("duration_off_days")
    private Integer thoiGianNgungNgay;

    @JsonProperty("purpose")
    private String mucDich;

    @JsonProperty("other_purpose_details")
    private String mucDichKhacGhiRo;

    public static StopInstructionResponse from(MedicationDiscontinuation row) {
        return StopInstructionResponse.builder()
                .chiDanId(row.getDiscontinuationId() == null ? null : String.valueOf(row.getDiscontinuationId()))
                .thuocCanNgung(row.getMedicationToStop())
                .ngungTuNgay(row.getStopDate())
                .thoiGianNgungNgay(row.getDiscontinuationDays())
                .mucDich(row.getPurpose())
                .mucDichKhacGhiRo(row.getOtherPurposeDescription())
                .build();
    }
}
