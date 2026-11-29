package com.example.drmayday.features.medicalrecord.dto;

import com.example.drmayday.entity.PreviousDiseaseEpisode;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PreviousEpisodesResponse {
    @JsonProperty("record_id") private Long recordId;
    @JsonProperty("previous_episode_history_id") private Long previousEpisodeHistoryId;
    @JsonProperty("had_similar_previous_episodes") private Boolean hadSimilarPreviousEpisodes;
    @JsonProperty("age_at_onset") private Short ageAtOnset;
    @JsonProperty("previous_episode_count") private Integer previousEpisodeCount;
    @JsonProperty("episode_course") private String episodeCourse;
    @JsonProperty("wheal_manifestation") private Boolean whealManifestation;
    @JsonProperty("angioedema_manifestation") private Boolean angioedemaManifestation;
    @JsonProperty("other_manifestation_details") private String otherManifestationDetails;
    @JsonProperty("previous_hospitalization") private String previousHospitalization;
    @JsonProperty("hospitalization_count") private Integer hospitalizationCount;
    @JsonProperty("time_since_last_episode") private BigDecimal timeSinceLastEpisode;
    @JsonProperty("previous_episode_course") private String previousEpisodeCourse;

    public static PreviousEpisodesResponse from(PreviousDiseaseEpisode entity) {
        return PreviousEpisodesResponse.builder()
                .recordId(entity.getMedicalRecordId())
                .previousEpisodeHistoryId(entity.getPreviousDiseaseEpisodeId())
                .hadSimilarPreviousEpisodes(entity.getPreviousSimilarEpisodes())
                .ageAtOnset(entity.getOnsetAge())
                .previousEpisodeCount(entity.getPreviousEpisodeCount())
                .episodeCourse(entity.getDiseaseCoursePattern())
                .whealManifestation(entity.getWhealManifestation())
                .angioedemaManifestation(entity.getAngioedemaManifestation())
                .otherManifestationDetails(entity.getOtherManifestationDescription())
                .previousHospitalization(entity.getPreviouslyHospitalized())
                .hospitalizationCount(entity.getHospitalizationCount())
                .timeSinceLastEpisode(entity.getTimeSinceLastEpisode())
                .previousEpisodeCourse(entity.getPreviousEpisodeCourse())
                .build();
    }
}
