package com.example.drmayday.features.medicalrecord.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClassifyQuestionResponse {

    @JsonProperty("id")
    private String id;

    @JsonProperty("question_text")
    private String questionText;

    @JsonProperty("order")
    private Integer order;

    @JsonProperty("template_id")
    private String templateId;

    @JsonProperty("options")
    @Builder.Default
    private List<OptionResponse> options = List.of();

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OptionResponse {

        @JsonProperty("id")
        private String id;

        @JsonProperty("option_value")
        private String optionValue;

        @JsonProperty("option_label")
        private String optionLabel;

        @JsonProperty("template_id")
        private String templateId;
    }
}
