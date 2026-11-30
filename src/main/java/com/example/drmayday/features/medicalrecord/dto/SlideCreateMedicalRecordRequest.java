package com.example.drmayday.features.medicalrecord.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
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
public class SlideCreateMedicalRecordRequest {

    @NotBlank(message = "2001")
    @JsonProperty("template_id")
    private String templateId;

    @JsonProperty("status")
    private String status;

    @NotNull(message = "2001")
    @Valid
    @JsonProperty("answers")
    private List<AnswerItem> answers;

    @JsonProperty("patient_id")
    private String patientId;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AnswerItem {

        @NotBlank(message = "2001")
        @JsonProperty("question_id")
        private String questionId;

        @JsonProperty("question_option_id")
        private String questionOptionId;

        @JsonProperty("answer_text")
        private String answerText;

        @JsonProperty("answer_value")
        private String answerValue;

        @JsonProperty("attachments")
        private List<Object> attachments;
    }
}
