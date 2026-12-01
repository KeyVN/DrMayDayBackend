package com.example.drmayday.features.media.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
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
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AttachmentResponse {

    @JsonProperty("attachment_id")
    private Long attachmentId;

    @JsonProperty("record_id")
    private Long recordId;

    @JsonProperty("original_file_name")
    private String originalFileName;

    @JsonProperty("file_url")
    private String url;

    @JsonProperty("file_format")
    private String fileFormat;

    @JsonProperty("media_type")
    private String mediaType;

    @JsonProperty("file_size_bytes")
    private Long sizeBytes;

    @JsonProperty("purpose_category")
    private String purposeCategory;

    @JsonProperty("file_description")
    private String fileDescription;

    @JsonProperty("created_at")
    private OffsetDateTime createdAt;
}
