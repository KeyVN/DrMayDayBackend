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
public class CreateTemplateRequest {

    @JsonProperty("id")
    @JsonAlias({"code_template", "codeTemplate", "template_id", "templateId"})
    private String id;

    @NotBlank(message = "2001")
    @JsonProperty("name")
    @JsonAlias("ten_bieu_mau")
    private String name;

    @JsonProperty("description")
    @JsonAlias("mo_ta")
    private String description;

    @JsonProperty("version")
    @JsonAlias("phien_ban")
    private String version;

    @NotBlank(message = "2001")
    @JsonProperty("medical_record_type")
    @JsonAlias({"medicalRecordType", "loai_benh_an"})
    private String medicalRecordType;

    @JsonProperty("is_active")
    @JsonAlias("isActive")
    private Object isActive;
}
