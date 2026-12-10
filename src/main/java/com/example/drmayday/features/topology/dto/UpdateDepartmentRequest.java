package com.example.drmayday.features.topology.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Size;

/**
 * Request DTO for updating a department. Omitted fields remain unchanged.
 */
public class UpdateDepartmentRequest {

    @Size(max = 150, message = "2003")
    @JsonProperty("name")
    private String name;

    @JsonProperty("description")
    private String description;

    private boolean descriptionProvided;

    @JsonProperty("active")
    private Boolean active;

    public UpdateDepartmentRequest() {
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
        this.descriptionProvided = true;
    }

    public boolean isDescriptionProvided() {
        return descriptionProvided;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }
}
