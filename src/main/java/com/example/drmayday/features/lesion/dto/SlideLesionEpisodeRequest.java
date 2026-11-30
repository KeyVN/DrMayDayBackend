package com.example.drmayday.features.lesion.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.groups.Default;
import lombok.Getter;
import lombok.NoArgsConstructor;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Slide 9 (lesion02 / lesion04) request payload for creating or updating a Lesion Episode.
 */
@Getter
@NoArgsConstructor
public class SlideLesionEpisodeRequest {

    public interface Create extends Default {
    }

    @JsonProperty("medical_record_id")
    private String medicalRecordId;

    @NotBlank(groups = Create.class, message = "2001")
    @JsonProperty("name")
    private String name;

    @NotNull(groups = Create.class, message = "2001")
    @JsonProperty("occurred_at")
    private OffsetDateTime occurredAt;

    @JsonProperty("context_tags")
    @JsonDeserialize(using = ContextTagsDeserializer.class)
    private List<String> contextTags;

    @JsonProperty("context_other")
    private String contextOther;

    @JsonProperty("medication_name")
    private String medicationName;

    @DecimalMin(value = "0", message = "2003")
    @JsonProperty("medication_taken_ago")
    @JsonDeserialize(using = FlexibleNumberDeserializer.class)
    private BigDecimal medicationTakenAgo;

    @JsonProperty("medication_unit")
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

    public void setMedicalRecordId(String medicalRecordId) {
        this.medicalRecordId = medicalRecordId;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setOccurredAt(OffsetDateTime occurredAt) {
        this.occurredAt = occurredAt;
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
        private final SlideLesionEpisodeRequest instance = new SlideLesionEpisodeRequest();

        public Builder medicalRecordId(String medicalRecordId) {
            instance.setMedicalRecordId(medicalRecordId);
            return this;
        }

        public Builder name(String name) {
            instance.setName(name);
            return this;
        }

        public Builder occurredAt(OffsetDateTime occurredAt) {
            instance.setOccurredAt(occurredAt);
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

        public SlideLesionEpisodeRequest build() {
            return instance;
        }
    }

    /**
     * Deserializes `context_tags` from either a JSON array of strings or a serialized JSON array string.
     */
    public static class ContextTagsDeserializer extends ValueDeserializer<List<String>> {

        private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();

        @Override
        @SuppressWarnings("unchecked")
        public List<String> deserialize(JsonParser p, DeserializationContext ctxt) throws JacksonException {
            JsonToken token = p.currentToken();
            if (token == JsonToken.VALUE_NULL) {
                return null;
            }
            if (token == JsonToken.START_ARRAY) {
                JsonNode arrayNode = p.readValueAsTree();
                return extractTagsFromArray(arrayNode, ctxt);
            }
            if (token == JsonToken.VALUE_STRING) {
                String raw = p.getString();
                if (raw == null) {
                    return null;
                }
                String trimmed = raw.trim();
                if (trimmed.isEmpty()) {
                    return List.of();
                }
                if (trimmed.startsWith("[") || trimmed.startsWith("{")) {
                    JsonNode parsed;
                    try {
                        parsed = JSON_MAPPER.readTree(trimmed);
                    } catch (JacksonException ex) {
                        return ctxt.reportInputMismatch(List.class,
                                "context_tags không phải chuỗi JSON hợp lệ");
                    }
                    if (!parsed.isArray()) {
                        return ctxt.reportInputMismatch(List.class,
                                "context_tags phải là mảng chuỗi");
                    }
                    return extractTagsFromArray(parsed, ctxt);
                }
                return List.of(trimmed);
            }
            return (List<String>) ctxt.handleUnexpectedToken(List.class, p);
        }

        private List<String> extractTagsFromArray(JsonNode arrayNode, DeserializationContext ctxt)
                throws JacksonException {
            Set<String> seen = new LinkedHashSet<>();
            List<String> result = new ArrayList<>();
            for (JsonNode element : arrayNode) {
                if (!element.isString()) {
                    return ctxt.reportInputMismatch(List.class,
                            "Mỗi phần tử trong context_tags phải là chuỗi");
                }
                String trimmed = element.asString().trim();
                if (!trimmed.isEmpty() && seen.add(trimmed)) {
                    result.add(trimmed);
                }
            }
            return List.copyOf(result);
        }
    }

    /**
     * Deserializes numeric or string-encoded numeric values, treating blank strings as null.
     */
    public static class FlexibleNumberDeserializer extends ValueDeserializer<BigDecimal> {

        @Override
        public BigDecimal deserialize(JsonParser p, DeserializationContext ctxt) throws JacksonException {
            JsonToken token = p.currentToken();
            if (token == JsonToken.VALUE_NULL) {
                return null;
            }
            if (token == JsonToken.VALUE_NUMBER_INT || token == JsonToken.VALUE_NUMBER_FLOAT) {
                return p.getDecimalValue();
            }
            if (token == JsonToken.VALUE_STRING) {
                String raw = p.getString();
                if (raw == null || raw.isBlank()) {
                    return null;
                }
                try {
                    return new BigDecimal(raw.trim());
                } catch (NumberFormatException ex) {
                    return (BigDecimal) ctxt.handleWeirdStringValue(BigDecimal.class, raw,
                            "Giá trị số không hợp lệ");
                }
            }
            return (BigDecimal) ctxt.handleUnexpectedToken(BigDecimal.class, p);
        }
    }
}
