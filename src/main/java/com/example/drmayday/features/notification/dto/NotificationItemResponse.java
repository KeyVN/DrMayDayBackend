package com.example.drmayday.features.notification.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationItemResponse {

    @JsonProperty("id")
    private String id;

    @JsonProperty("title")
    private String title;

    @JsonProperty("body")
    private String body;

    @JsonProperty("type")
    private String type;

    @JsonProperty("reference_id")
    private String referenceId;

    @JsonProperty("is_read")
    private Boolean isRead;

    @JsonProperty("created_at")
    private OffsetDateTime createdAt;
}
