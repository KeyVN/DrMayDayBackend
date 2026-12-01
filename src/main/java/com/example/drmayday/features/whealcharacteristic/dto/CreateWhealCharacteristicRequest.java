package com.example.drmayday.features.whealcharacteristic.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateWhealCharacteristicRequest {

    @JsonProperty("characteristic_name")
    private String characteristicName;

    @JsonProperty("description")
    private String description;
}
