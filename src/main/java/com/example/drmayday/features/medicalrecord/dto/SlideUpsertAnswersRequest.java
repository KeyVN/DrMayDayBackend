package com.example.drmayday.features.medicalrecord.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SlideUpsertAnswersRequest {

    @NotNull(message = "2001")
    @Valid
    @JsonProperty("answers")
    private List<SlideCreateMedicalRecordRequest.AnswerItem> answers;
}
