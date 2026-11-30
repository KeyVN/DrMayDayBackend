package com.example.drmayday.features.lesion.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Slide 9 paginated response wrapper for Lesion Episodes (`items`, `page`, `limit`, `total_records`, `total_pages`).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SlideLesionPageResponse {

    @JsonProperty("items")
    @Builder.Default
    private List<SlideLesionEpisodeResponse> items = List.of();

    @JsonProperty("page")
    private int page;

    @JsonProperty("limit")
    private int limit;

    @JsonProperty("total_records")
    private long totalRecords;

    @JsonProperty("total_pages")
    private int totalPages;
}
