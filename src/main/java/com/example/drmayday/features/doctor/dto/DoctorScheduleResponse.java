package com.example.drmayday.features.doctor.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDate;
import java.util.List;

public record DoctorScheduleResponse(
        @JsonProperty("reference_date") LocalDate referenceDate,
        @JsonProperty("filter") String filter,
        @JsonProperty("total") int total,
        @JsonProperty("items") List<DoctorScheduleItemResponse> items
) {
}
