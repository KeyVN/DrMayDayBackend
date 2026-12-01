package com.example.drmayday.features.whealcharacteristic.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.ALWAYS)
public class WhealCharacteristicResponse {

    @JsonProperty("wheal_characteristic_id")
    private Long whealCharacteristicId;

    @JsonProperty("characteristic_name")
    private String characteristicName;

    @JsonProperty("description")
    private String description;
}
