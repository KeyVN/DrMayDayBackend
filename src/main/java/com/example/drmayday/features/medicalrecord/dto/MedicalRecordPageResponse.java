package com.example.drmayday.features.medicalrecord.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;
import org.springframework.data.domain.Page;

import java.util.List;

@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class MedicalRecordPageResponse {
    @JsonProperty("content") private List<MedicalRecordResponse> items;
    @JsonProperty("number") private int page;
    @JsonProperty("size") private int pageSize;
    @JsonProperty("totalElements") private long totalItems;
    @JsonProperty("totalPages") private int totalPages;

    public static MedicalRecordPageResponse from(Page<MedicalRecordResponse> records) {
        return MedicalRecordPageResponse.builder()
                .items(records.getContent())
                .page(records.getNumber())
                .pageSize(records.getSize())
                .totalItems(records.getTotalElements())
                .totalPages(records.getTotalPages())
                .build();
    }
}
