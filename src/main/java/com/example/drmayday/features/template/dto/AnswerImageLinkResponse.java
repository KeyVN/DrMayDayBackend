package com.example.drmayday.features.template.dto;

import com.example.drmayday.features.media.dto.ImageAttachmentResponse;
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
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AnswerImageLinkResponse {

    @JsonProperty("id")
    private String id;

    @JsonProperty("medical_record_id")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String medicalRecordId;

    @JsonProperty("question_id")
    private String questionId;

    @JsonProperty("option_value")
    private String optionValue;

    @JsonProperty("attachment_id")
    private String attachmentId;

    @JsonProperty("attachment")
    private ImageAttachmentResponse attachment;

    @JsonProperty("created_at")
    private OffsetDateTime createdAt;
}
