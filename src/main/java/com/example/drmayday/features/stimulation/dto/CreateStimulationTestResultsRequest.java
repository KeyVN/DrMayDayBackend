package com.example.drmayday.features.stimulation.dto;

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
public class CreateStimulationTestResultsRequest {

    @JsonProperty("items")
    private List<StimulationTestResultInput> items;
}
