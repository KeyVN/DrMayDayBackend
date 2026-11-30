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
public class ImageAttachmentResponse {

    @JsonProperty("id")
    private String id;

    @JsonProperty("attachment_id")
    private String attachmentId;

    @JsonProperty("file_url")
    private String fileUrl;

    @JsonProperty("media_type")
    private String mediaType;

    @JsonProperty("category")
    private String category;

    @JsonProperty("description")
    private String description;

    @JsonProperty("size_bytes")
    private Long sizeBytes;

    @JsonProperty("mime_type")
    private String mimeType;

    @JsonProperty("created_at")
    private OffsetDateTime createdAt;
}
