package com.example.drmayday.features.uas7.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Slide 6 (uas702 / uas704) UAS7 daily entry response matching DrMayDayMobile Zod schema.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SlideUas7HistoryEntryResponse {

    @JsonProperty("id")
    private String id;

    @JsonProperty("medical_record_id")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String medicalRecordId;

    @JsonProperty("score_date")
    private LocalDate scoreDate;

    @JsonProperty("hss7")
    private Integer hss7;

    @JsonProperty("iss7")
    private Integer iss7;

    @JsonProperty("daily_total")
    private Integer dailyTotal;

    @JsonProperty("note")
    private String note;

    @JsonProperty("created_at")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private OffsetDateTime createdAt;
}
