package com.example.drmayday.features.doctor.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record DoctorPatientPageResponse(
        @JsonProperty("items") List<DoctorPatientResponse> items,
        @JsonProperty("page") int page,
        @JsonProperty("limit") int limit,
        @JsonProperty("total_records") long totalRecords,
        @JsonProperty("total_pages") int totalPages
) {
}
