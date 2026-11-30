package com.example.drmayday.features.template.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TemplateOptionResponse {

    @JsonProperty("id")
    private String id;

    @JsonProperty("option_value")
    private String optionValue;

    @JsonProperty("option_label")
    private String optionLabel;

    @JsonProperty("trigger_image_upload")
    private Boolean triggerImageUpload;

    @JsonProperty("order")
    private Integer order;
}
