package com.example.drmayday.features.template.dto;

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
public class LinkAnswerImageRequest {

    @JsonProperty("medical_record_id")
    private String medicalRecordId;

    @NotBlank(message = "2001")
    @JsonProperty("question_id")
    private String questionId;

    @JsonProperty("option_value")
    private String optionValue;

    @NotBlank(message = "2001")
    @JsonProperty("attachment_id")
    private String attachmentId;
}
