package com.example.drmayday.features.labrequest.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LabRequestItemResultResponse {

    @JsonProperty("id")
    private String id;

    @JsonProperty("test_name")
    private String testName;

    @JsonProperty("description")
    private String description;

    @JsonProperty("result_id")
    private String resultId;

    @JsonProperty("result_value")
    private String resultValue;

    @JsonProperty("result_note")
    private String resultNote;

    // Mobile Zod schema defines updated_at as z.string().optional() (non-nullable), so omit when null.
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonProperty("updated_at")
    private OffsetDateTime updatedAt;
}
