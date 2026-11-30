package com.example.drmayday.features.uas7.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * Slide 6 (uas702) daily UAS7 submission payload matching DrMayDayMobile contract.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SlideSubmitUas7ScoreRequest {

    @NotBlank(message = "2001")
    @JsonProperty("medical_record_id")
    private String medicalRecordId;

    @NotNull(message = "2001")
    @JsonProperty("score_date")
    private LocalDate scoreDate;

    @NotNull(message = "2001")
    @Min(value = 0, message = "2003")
    @Max(value = 3, message = "2003")
    @JsonProperty("hss7")
    private Integer hss7;

    @NotNull(message = "2001")
    @Min(value = 0, message = "2003")
    @Max(value = 3, message = "2003")
    @JsonProperty("iss7")
    private Integer iss7;

    @JsonProperty("note")
    private String note;
}
