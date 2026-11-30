package com.example.drmayday.features.template.dto;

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
public class TemplateQuestionResponse {

    @JsonProperty("id")
    private String id;

    @JsonProperty("section_id")
    private String sectionId;

    @JsonProperty("question_text")
    private String questionText;

    @JsonProperty("question_type")
    private String questionType;

    @JsonProperty("allow_image")
    private Boolean allowImage;

    @JsonProperty("is_required")
    private Boolean isRequired;

    @JsonProperty("order")
    private Integer order;

    @JsonProperty("placeholder")
    private String placeholder;

    @JsonProperty("help_text")
    private String helpText;

    @JsonProperty("parent_question_id")
    private String parentQuestionId;

    @JsonProperty("show_if_answer")
    private Object showIfAnswer;

    @JsonProperty("condition_rules")
    private Object conditionRules;

    @JsonProperty("max_images")
    private Integer maxImages;

    @JsonProperty("options")
    @Builder.Default
    private List<TemplateOptionResponse> options = List.of();
}
