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
public class LabRequestItemInputDto {

    @NotBlank(message = "2001")
    @JsonProperty("test_name")
    private String testName;

    @JsonProperty("description")
    private String description;
}
