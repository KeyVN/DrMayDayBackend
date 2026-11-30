package com.example.drmayday.features.medicalrecord.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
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
public class ClassifyTemplateRequest {

    @NotNull(message = "2001")
    @Valid
    @JsonProperty("answers")
    private List<AnswerItem> answers;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AnswerItem {

        @JsonProperty("question_id")
        private String questionId;

        @JsonProperty("option_id")
        private String optionId;

        @JsonProperty("option_value")
        private String optionValue;
    }
}
