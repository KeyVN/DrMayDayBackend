package com.example.drmayday.features.uas7.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Slide 6 (uas701) eligibility response contract matching DrMayDayMobile Zod schema.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SlideUas7EligibilityResponse {

    @JsonProperty("eligible")
    private boolean eligible;

    @JsonProperty("medical_record_id")
    private String medicalRecordId;

    @JsonProperty("reason")
    private String reason;
}
