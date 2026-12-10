package com.example.drmayday.features.testtype.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.ALWAYS)
public class TestTypeResponse {

    @JsonProperty("test_type_id")
    private Long testTypeId;

    @JsonProperty("test_type_name")
    private String testTypeName;

    @JsonProperty("procedure_method")
    private String procedureMethod;

    @JsonProperty("standard_duration")
    private BigDecimal standardDuration;
}
