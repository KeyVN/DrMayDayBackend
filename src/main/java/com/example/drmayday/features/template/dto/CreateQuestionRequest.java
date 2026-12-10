package com.example.drmayday.features.template.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateQuestionRequest {

    @JsonProperty("id")
    @JsonAlias({"question_id", "questionId"})
    private String id;

    @NotBlank(message = "2001")
    @JsonProperty("question_text")
    @JsonAlias({"questionText", "noi_dung_cau_hoi"})
    private String questionText;

    @NotBlank(message = "2001")
    @JsonProperty("question_type")
    @JsonAlias({"questionType", "loai_cau_hoi"})
    private String questionType;

    @JsonProperty("allow_image")
    @JsonAlias({"allowImage", "cho_phep_anh"})
    private Object allowImage;

    @JsonProperty("is_required")
    @JsonAlias({"isRequired", "bat_buoc"})
    private Object isRequired;

    @JsonProperty("order")
    @JsonAlias({"display_order", "displayOrder", "thu_tu"})
    private Integer order;

    @JsonProperty("placeholder")
    @JsonAlias("goi_y_nhap")
    private String placeholder;

    @JsonProperty("help_text")
    @JsonAlias({"helpText", "huong_dan_phu"})
    private String helpText;

    @JsonProperty("parent_question_id")
    @JsonAlias("parentQuestionId")
    private String parentQuestionId;

    @JsonProperty("show_if_answer")
    @JsonAlias("showIfAnswer")
    private Object showIfAnswer;

    @JsonProperty("condition_rules")
    @JsonAlias("conditionRules")
    private Object conditionRules;

    @JsonProperty("max_images")
    @JsonAlias({"maxImages", "so_anh_toi_da"})
    private Integer maxImages;

    @Valid
    @JsonProperty("options")
    private List<QuestionOptionRequest> options;
}
