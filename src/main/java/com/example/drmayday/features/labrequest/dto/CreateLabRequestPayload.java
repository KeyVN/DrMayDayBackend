package com.example.drmayday.features.labrequest.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateLabRequestPayload {

    @NotBlank(message = "2001")
    @JsonProperty("medical_record_id")
    private String medicalRecordId;

    @JsonProperty("note")
    private String note;

    @NotEmpty(message = "2001")
    @JsonProperty("items")
    private List<@Valid @NotNull(message = "2001") LabRequestItemInputDto> items;
}
