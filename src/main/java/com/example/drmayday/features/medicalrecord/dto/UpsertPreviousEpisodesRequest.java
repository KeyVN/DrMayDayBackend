package com.example.drmayday.features.medicalrecord.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class UpsertPreviousEpisodesRequest {
    @NotNull(message = "2001")
    @JsonProperty("record_id") private Long recordId;
    @JsonProperty("had_similar_previous_episodes") private Boolean hadSimilarPreviousEpisodes;
    @JsonProperty("age_at_onset") private Integer ageAtOnset;
    @JsonProperty("previous_episode_count") private Integer previousEpisodeCount;
    @JsonProperty("episode_course") private String episodeCourse;
    @JsonProperty("wheal_manifestation") private Boolean whealManifestation;
    @JsonProperty("angioedema_manifestation") private Boolean angioedemaManifestation;
    @JsonProperty("other_manifestation_details") private String otherManifestationDetails;
    @JsonProperty("previous_hospitalization") private String previousHospitalization;
    @JsonProperty("hospitalization_count") private Integer hospitalizationCount;
    @JsonProperty("time_since_last_episode") private BigDecimal timeSinceLastEpisode;
    @JsonProperty("previous_episode_course") private String previousEpisodeCourse;
}
