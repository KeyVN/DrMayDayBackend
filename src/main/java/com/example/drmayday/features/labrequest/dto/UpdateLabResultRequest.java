package com.example.drmayday.features.labrequest.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateLabResultRequest {

    // Accepted optionally so full Mobile LabResultUpdatePayload does not trigger Jackson 3 UnrecognizedPropertyException.
    @JsonProperty("lab_request_item_id")
    private String labRequestItemId;

    @NotBlank(message = "2001")
    @JsonProperty("result_value")
    private String resultValue;

    @JsonProperty("result_note")
    private String resultNote;
}
