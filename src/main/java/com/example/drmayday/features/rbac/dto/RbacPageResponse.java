package com.example.drmayday.features.rbac.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record RbacPageResponse<T>(
        @JsonProperty("items") List<T> items,
        @JsonProperty("page") int page,
        @JsonProperty("page_size") int pageSize,
        @JsonProperty("total_items") long totalItems,
        @JsonProperty("total_pages") int totalPages) {
}
