package com.example.drmayday.features.lesion.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.groups.Default;
import lombok.Getter;
import lombok.NoArgsConstructor;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Slide 9 (lphoto01 / lphoto03) request payload for creating or updating a Lesion Photo.
 */
@Getter
@NoArgsConstructor
public class SlideLesionPhotoRequest {

    public interface Create extends Default {
    }

    @NotBlank(groups = Create.class, message = "2001")
    @JsonProperty("location_id")
    private String locationId;

    @NotBlank(groups = Create.class, message = "2001")
    @JsonProperty("attachment_id")
    private String attachmentId;

    @NotBlank(groups = Create.class, message = "2001")
    @JsonProperty("milestone")
    @JsonAlias("progression_stage")
    private String milestone;

    @NotNull(groups = Create.class, message = "2001")
    @JsonProperty("taken_at")
    @JsonAlias("captured_at")
    private OffsetDateTime takenAt;

    @NotNull(groups = Create.class, message = "2001")
    @Min(value = 0, message = "2003")
    @Max(value = 10, message = "2003")
    @JsonProperty("itch_score")
    @JsonAlias("diem_ngua_nrs")
    private Integer itchScore;

    @NotNull(groups = Create.class, message = "2001")
    @Min(value = 0, message = "2003")
    @Max(value = 10, message = "2003")
    @JsonProperty("pain_score")
    @JsonAlias("diem_dau_nrs")
    private Integer painScore;

    @NotNull(groups = Create.class, message = "2001")
    @Min(value = 0, message = "2003")
    @Max(value = 10, message = "2003")
    @JsonProperty("burn_score")
    @JsonAlias("diem_bong_rat_nrs")
    private Integer burnScore;

    @Min(value = 0, message = "2003")
    @JsonProperty("hives_count")
    @JsonAlias("wheal_count")
    @JsonDeserialize(using = FlexibleIntegerDeserializer.class)
    private Integer hivesCount;

    @DecimalMin(value = "0", message = "2003")
    @JsonProperty("local_auas")
    @JsonAlias("local_auas_index")
    @JsonDeserialize(using = SlideLesionEpisodeRequest.FlexibleNumberDeserializer.class)
    private BigDecimal localAuas;

    @JsonProperty("annotated_url")
    @JsonAlias("photo_url")
    private String annotatedUrl;

    @JsonIgnore
    private boolean hivesCountProvided;

    @JsonIgnore
    private boolean localAuasProvided;

    @JsonIgnore
    private boolean annotatedUrlProvided;

    public void setLocationId(String locationId) {
        this.locationId = locationId;
    }

    public void setAttachmentId(String attachmentId) {
        this.attachmentId = attachmentId;
    }

    public void setMilestone(String milestone) {
        this.milestone = milestone;
    }

    public void setTakenAt(OffsetDateTime takenAt) {
        this.takenAt = takenAt;
    }

    public void setItchScore(Integer itchScore) {
        this.itchScore = itchScore;
    }

    public void setPainScore(Integer painScore) {
        this.painScore = painScore;
    }

    public void setBurnScore(Integer burnScore) {
        this.burnScore = burnScore;
    }

    public void setHivesCount(Integer hivesCount) {
        this.hivesCount = hivesCount;
        this.hivesCountProvided = true;
    }

    public void setLocalAuas(BigDecimal localAuas) {
        this.localAuas = localAuas;
        this.localAuasProvided = true;
    }

    public void setAnnotatedUrl(String annotatedUrl) {
        this.annotatedUrl = annotatedUrl;
        this.annotatedUrlProvided = true;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private final SlideLesionPhotoRequest instance = new SlideLesionPhotoRequest();

        public Builder locationId(String locationId) {
            instance.setLocationId(locationId);
            return this;
        }

        public Builder attachmentId(String attachmentId) {
            instance.setAttachmentId(attachmentId);
            return this;
        }

        public Builder milestone(String milestone) {
            instance.setMilestone(milestone);
            return this;
        }

        public Builder takenAt(OffsetDateTime takenAt) {
            instance.setTakenAt(takenAt);
            return this;
        }

        public Builder itchScore(Integer itchScore) {
            instance.setItchScore(itchScore);
            return this;
        }

        public Builder painScore(Integer painScore) {
            instance.setPainScore(painScore);
            return this;
        }

        public Builder burnScore(Integer burnScore) {
            instance.setBurnScore(burnScore);
            return this;
        }

        public Builder hivesCount(Integer hivesCount) {
            instance.setHivesCount(hivesCount);
            return this;
        }

        public Builder localAuas(BigDecimal localAuas) {
            instance.setLocalAuas(localAuas);
            return this;
        }

        public Builder annotatedUrl(String annotatedUrl) {
            instance.setAnnotatedUrl(annotatedUrl);
            return this;
        }

        public SlideLesionPhotoRequest build() {
            return instance;
        }
    }

    /**
     * Deserializes integer or numeric string values, treating blank strings as null.
     */
    public static class FlexibleIntegerDeserializer extends ValueDeserializer<Integer> {

        @Override
        public Integer deserialize(JsonParser p, DeserializationContext ctxt) throws JacksonException {
            JsonToken token = p.currentToken();
            if (token == JsonToken.VALUE_NULL) {
                return null;
            }
            if (token == JsonToken.VALUE_NUMBER_INT) {
                return p.getIntValue();
            }
            if (token == JsonToken.VALUE_NUMBER_FLOAT) {
                BigDecimal dec = p.getDecimalValue();
                try {
                    return dec.intValueExact();
                } catch (ArithmeticException ex) {
                    return (Integer) ctxt.handleWeirdStringValue(Integer.class, dec.toPlainString(),
                            "Giá trị phải là số nguyên");
                }
            }
            if (token == JsonToken.VALUE_STRING) {
                String raw = p.getString();
                if (raw == null || raw.isBlank()) {
                    return null;
                }
                try {
                    return Integer.valueOf(raw.trim());
                } catch (NumberFormatException ex) {
                    return (Integer) ctxt.handleWeirdStringValue(Integer.class, raw,
                            "Giá trị số nguyên không hợp lệ");
                }
            }
            return (Integer) ctxt.handleUnexpectedToken(Integer.class, p);
        }
    }
}
