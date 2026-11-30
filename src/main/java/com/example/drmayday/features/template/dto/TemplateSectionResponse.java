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
public class TemplateSectionResponse {

    @JsonProperty("id")
    private String id;

    @JsonProperty("template_id")
    private String templateId;

    @JsonProperty("title")
    private String title;

    @JsonProperty("description")
    private String description;

    @JsonProperty("filled_by")
    private String filledBy;

    @JsonProperty("order")
    private Integer order;

    @JsonProperty("is_required")
    private Boolean isRequired;

    @JsonProperty("questions")
    @Builder.Default
    private List<TemplateQuestionResponse> questions = List.of();
}
