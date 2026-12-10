package com.example.drmayday.features.template.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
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
public class QuestionOptionRequest {

    @JsonProperty("id")
    @JsonAlias({"option_id", "optionId"})
    private String id;

    @NotBlank(message = "2001")
    @JsonProperty("option_value")
    @JsonAlias({"optionValue", "gia_tri_lua_chon"})
    private String optionValue;

    @NotBlank(message = "2001")
    @JsonProperty("option_label")
    @JsonAlias({"optionLabel", "nhan_hien_thi"})
    private String optionLabel;

    @JsonProperty("trigger_image_upload")
    @JsonAlias({"triggerImageUpload", "kich_hoat_tai_anh"})
    private Object triggerImageUpload;

    @JsonProperty("order")
    @JsonAlias({"display_order", "displayOrder", "thu_tu"})
    private Integer order;
}
