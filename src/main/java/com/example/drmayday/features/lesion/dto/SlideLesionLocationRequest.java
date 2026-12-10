package com.example.drmayday.features.lesion.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.groups.Default;
import lombok.Getter;
import lombok.NoArgsConstructor;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.math.BigDecimal;
import java.util.List;

/**
 * Slide 9 (loc03 / loc04) request payload for creating or updating a Lesion Location.
 */
@Getter
@NoArgsConstructor
public class SlideLesionLocationRequest {

    public interface Create extends Default {
    }

    @NotBlank(groups = Create.class, message = "2001")
    @JsonProperty("episode_id")
    private String episodeId;

    @NotBlank(groups = Create.class, message = "2001")
    @JsonProperty("body_part")
    @JsonAlias("body_location")
    private String bodyPart;

    @JsonProperty("context_tags")
    @JsonAlias("occurrence_context")
    @JsonDeserialize(using = SlideLesionEpisodeRequest.ContextTagsDeserializer.class)
    private List<String> contextTags;

    @JsonProperty("context_other")
    @JsonAlias("other_occurrence_context")
    private String contextOther;

    @JsonProperty("medication_name")
    @JsonAlias("related_medicine_name")
    private String medicationName;

    @DecimalMin(value = "0", message = "2003")
    @JsonProperty("medication_taken_ago")
    @JsonAlias("medication_duration_before_onset")
    @JsonDeserialize(using = SlideLesionEpisodeRequest.FlexibleNumberDeserializer.class)
    private BigDecimal medicationTakenAgo;

    @JsonProperty("medication_unit")
    @JsonAlias("time_unit")
    private String medicationUnit;

    @JsonProperty("description")
    private String description;

    @JsonIgnore
    private boolean contextTagsProvided;

    @JsonIgnore
    private boolean contextOtherProvided;

    @JsonIgnore
    private boolean medicationNameProvided;

    @JsonIgnore
    private boolean medicationTakenAgoProvided;

    @JsonIgnore
    private boolean medicationUnitProvided;

    @JsonIgnore
    private boolean descriptionProvided;

    public void setEpisodeId(String episodeId) {
        this.episodeId = episodeId;
    }

    public void setBodyPart(String bodyPart) {
        this.bodyPart = bodyPart;
    }

    public void setContextTags(List<String> contextTags) {
        this.contextTags = contextTags;
        this.contextTagsProvided = true;
    }

    public void setContextOther(String contextOther) {
        this.contextOther = contextOther;
        this.contextOtherProvided = true;
    }

    public void setMedicationName(String medicationName) {
        this.medicationName = medicationName;
        this.medicationNameProvided = true;
    }

    public void setMedicationTakenAgo(BigDecimal medicationTakenAgo) {
        this.medicationTakenAgo = medicationTakenAgo;
        this.medicationTakenAgoProvided = true;
    }

    public void setMedicationUnit(String medicationUnit) {
        this.medicationUnit = medicationUnit;
        this.medicationUnitProvided = true;
    }

    public void setDescription(String description) {
        this.description = description;
        this.descriptionProvided = true;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private final SlideLesionLocationRequest instance = new SlideLesionLocationRequest();

        public Builder episodeId(String episodeId) {
            instance.setEpisodeId(episodeId);
            return this;
        }

        public Builder bodyPart(String bodyPart) {
            instance.setBodyPart(bodyPart);
            return this;
        }

        public Builder contextTags(List<String> contextTags) {
            instance.setContextTags(contextTags);
            return this;
        }

        public Builder contextOther(String contextOther) {
            instance.setContextOther(contextOther);
            return this;
        }

        public Builder medicationName(String medicationName) {
            instance.setMedicationName(medicationName);
            return this;
        }

        public Builder medicationTakenAgo(BigDecimal medicationTakenAgo) {
            instance.setMedicationTakenAgo(medicationTakenAgo);
            return this;
        }

        public Builder medicationUnit(String medicationUnit) {
            instance.setMedicationUnit(medicationUnit);
            return this;
        }

        public Builder description(String description) {
            instance.setDescription(description);
            return this;
        }

        public SlideLesionLocationRequest build() {
            return instance;
        }
    }
}
