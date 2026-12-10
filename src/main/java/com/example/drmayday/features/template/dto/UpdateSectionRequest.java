package com.example.drmayday.features.template.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateSectionRequest {

    @JsonProperty("title")
    @JsonAlias({"name", "tieu_de"})
    private String title;

    @JsonProperty("description")
    @JsonAlias("mo_ta")
    private String description;

    @JsonProperty("filled_by")
    @JsonAlias({"filledBy", "doi_tuong_dien"})
    private String filledBy;

    @JsonProperty("order")
    @JsonAlias({"display_order", "displayOrder", "thu_tu"})
    private Integer order;

    @JsonProperty("is_required")
    @JsonAlias({"isRequired", "bat_buoc"})
    private Object isRequired;
}
