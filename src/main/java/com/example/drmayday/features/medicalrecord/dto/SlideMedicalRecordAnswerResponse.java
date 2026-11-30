package com.example.drmayday.features.medicalrecord.dto;

import com.example.drmayday.features.media.dto.ImageAttachmentResponse;
import com.fasterxml.jackson.annotation.JsonInclude;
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
public class SlideMedicalRecordAnswerResponse {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonProperty("id")
    private String id;

    @JsonProperty("question_id")
    private String questionId;

    @JsonProperty("question_option_id")
    private String questionOptionId;

    @JsonProperty("answer_text")
    private String answerText;

    @JsonProperty("answer_value")
    private String answerValue;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonProperty("attachments")
    private List<ImageAttachmentResponse> attachments;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonProperty("updated_at")
    private OffsetDateTime updatedAt;
}
