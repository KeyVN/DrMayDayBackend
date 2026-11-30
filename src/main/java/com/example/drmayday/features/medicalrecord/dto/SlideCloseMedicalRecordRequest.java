package com.example.drmayday.features.medicalrecord.dto;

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
public class SlideCloseMedicalRecordRequest {

    @NotBlank(message = "2001")
    @JsonProperty("status")
    private String status;

    @JsonProperty("instructions")
    private String instructions;
}
