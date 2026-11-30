package com.example.drmayday.features.labrequest.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LabRequestRecordResponse {

    @JsonProperty("id")
    private String id;

    @JsonProperty("medical_record_id")
    private String medicalRecordId;

    @JsonProperty("note")
    private String note;

    @JsonProperty("created_at")
    private OffsetDateTime createdAt;

    @JsonProperty("items")
    private List<LabRequestItemResultResponse> items;
}
